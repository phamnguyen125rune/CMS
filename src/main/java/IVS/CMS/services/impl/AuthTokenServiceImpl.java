package IVS.CMS.services.impl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import IVS.CMS.domain.RefreshToken;
import IVS.CMS.domain.RoleSecurityPolicy;
import IVS.CMS.domain.User;
import IVS.CMS.repositories.RefreshTokenRepository;
import IVS.CMS.repositories.SecuritySettingsRepository;
import IVS.CMS.security.RequestMetadataResolver;
import IVS.CMS.security.SecurityService;
import IVS.CMS.services.AuthTokenService;
import IVS.CMS.services.SecuritySettingsService;
import IVS.CMS.services.dto.response.ResLoginDTO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Service
public class AuthTokenServiceImpl implements AuthTokenService {

    private static final long DEVICE_COOKIE_MAX_AGE_SECONDS = 365L * 86400L;

    @Value("${CMS.jwt.access-token-validity-in-seconds:86400}")
    private long accessTokenExpiration;

    @Value("${CMS.jwt.refresh-token-validity-in-seconds}")
    private long refreshTokenExpiration;

    @Value("${CMS.auth.refresh-cookie-secure}")
    private boolean refreshCookieSecure;

    private final SecurityService securityService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final SecuritySettingsService securitySettingsService;
    private final SecuritySettingsRepository securitySettingsRepository;

    public AuthTokenServiceImpl(
            SecurityService securityService,
            RefreshTokenRepository refreshTokenRepository,
            SecuritySettingsService securitySettingsService,
            SecuritySettingsRepository securitySettingsRepository) {
        this.securityService = securityService;
        this.refreshTokenRepository = refreshTokenRepository;
        this.securitySettingsService = securitySettingsService;
        this.securitySettingsRepository = securitySettingsRepository;
    }

    @Override
    @Transactional
    public ResLoginDTO issueTokens(User user, HttpServletResponse response) {
        return issueTokens(user, RequestMetadataResolver.currentRequest(), response, null);
    }

    @Override
    @Transactional
    public ResLoginDTO issueTokens(
            User user,
            HttpServletRequest request,
            HttpServletResponse response,
            String existingFamilyId) {
        if (!securitySettingsService.getSessionSettings().isMultiDeviceEnabled()) {
            refreshTokenRepository.deleteByUserId(user.getUserId());
        } else {
            enforceMaxSessions(user);
        }
        return saveAndBuildLoginResponse(user, request, response, existingFamilyId, null);
    }

    @Override
    @Transactional
    public ResLoginDTO rotateTokens(
            User user,
            RefreshToken previousToken,
            HttpServletRequest request,
            HttpServletResponse response) {
        boolean rotate = securitySettingsService.getSessionSettings().isRefreshRotationEnabled();
        if (!rotate) {
            ResLoginDTO.UserLogin userLogin = new ResLoginDTO.UserLogin(
                    user.getUserId(),
                    user.getEmail(),
                    user.getEmployeeCode(),
                    user.getFullName(),
                    user.getAvatarUrl());
            String accessToken = securityService.createAccessToken(userLogin);
            long accessSeconds = securitySettingsService.getSessionSettings().getAccessTokenMinutes() * 60L;
            long effectiveAccessExpiration = accessSeconds > 0 ? accessSeconds : accessTokenExpiration;
            ResLoginDTO result = new ResLoginDTO();
            result.setUser(userLogin);
            result.setAccessToken(accessToken);
            result.setExpiresIn(effectiveAccessExpiration);
            return result;
        }
        String familyId = previousToken.getTokenFamilyId() != null && !previousToken.getTokenFamilyId().isBlank()
                ? previousToken.getTokenFamilyId()
                : UUID.randomUUID().toString();
        return saveAndBuildLoginResponse(user, request, response, familyId, previousToken);
    }

    @Override
    public void clearRefreshTokenCookie(HttpServletResponse response) {
        setRefreshTokenCookie(response, "", 0);
    }

    private ResLoginDTO saveAndBuildLoginResponse(
            User user,
            HttpServletRequest request,
            HttpServletResponse response,
            String existingFamilyId,
            RefreshToken previousToken) {
        ResLoginDTO.UserLogin userLogin = new ResLoginDTO.UserLogin(
                user.getUserId(),
                user.getEmail(),
                user.getEmployeeCode(),
                user.getFullName(),
                user.getAvatarUrl());

        String accessToken = securityService.createAccessToken(userLogin);
        String refreshToken = securityService.createRefreshToken(userLogin);

        long refreshSeconds = securitySettingsService.getSessionSettings().getRefreshTokenDays() * 86400L;
        long effectiveRefreshExpiration = refreshSeconds > 0 ? refreshSeconds : refreshTokenExpiration;

        String deviceId = RequestMetadataResolver.resolveDeviceId(request);
        if (deviceId == null && previousToken != null) {
            deviceId = previousToken.getDeviceId();
        }
        if (deviceId == null) {
            deviceId = UUID.randomUUID().toString();
        }

        String userAgent = RequestMetadataResolver.resolveUserAgent(request);
        if (userAgent == null && previousToken != null) {
            userAgent = previousToken.getUserAgent();
        }
        String deviceName = RequestMetadataResolver.resolveDeviceName(userAgent);
        String ipAddress = RequestMetadataResolver.resolveClientIp(request);
        if (ipAddress == null && previousToken != null) {
            ipAddress = previousToken.getIpAddress();
        }

        String familyId = existingFamilyId != null && !existingFamilyId.isBlank()
                ? existingFamilyId
                : UUID.randomUUID().toString();

        RefreshToken storedRefreshToken = new RefreshToken();
        storedRefreshToken.setUserId(user.getUserId());
        storedRefreshToken.setToken(refreshToken);
        storedRefreshToken.setTokenFamilyId(familyId);
        storedRefreshToken.setDeviceId(deviceId);
        storedRefreshToken.setDeviceName(deviceName);
        storedRefreshToken.setIpAddress(ipAddress);
        storedRefreshToken.setUserAgent(userAgent);
        storedRefreshToken.setExpiredAt(LocalDateTime.now().plusSeconds(effectiveRefreshExpiration));
        storedRefreshToken.setCreatedBy(user.getUserId());

        long newTokenId = refreshTokenRepository.save(storedRefreshToken);
        if (previousToken != null && previousToken.getRefreshTokenId() != null) {
            refreshTokenRepository.markReplaced(previousToken.getRefreshTokenId(), newTokenId, user.getUserId());
        }

        setRefreshTokenCookie(response, refreshToken, effectiveRefreshExpiration);
        setDeviceIdCookie(response, deviceId);

        long accessSeconds = securitySettingsService.getSessionSettings().getAccessTokenMinutes() * 60L;
        long effectiveAccessExpiration = accessSeconds > 0 ? accessSeconds : accessTokenExpiration;

        ResLoginDTO result = new ResLoginDTO();
        result.setUser(userLogin);
        result.setAccessToken(accessToken);
        result.setExpiresIn(effectiveAccessExpiration);
        return result;
    }

    private void enforceMaxSessions(User user) {
        if (user == null || user.getRoleId() == null) {
            return;
        }
        RoleSecurityPolicy policy = securitySettingsRepository.findRolePolicyByRoleId(user.getRoleId()).orElse(null);
        if (policy == null || policy.getMaxSessions() <= 0) {
            return;
        }
        List<RefreshToken> active = refreshTokenRepository.findActiveByUserId(user.getUserId());
        int allowedBeforeNew = policy.getMaxSessions() - 1;
        if (active.size() > allowedBeforeNew) {
            for (int i = allowedBeforeNew; i < active.size(); i++) {
                RefreshToken oldest = active.get(i);
                if (oldest.getRefreshTokenId() != null) {
                    refreshTokenRepository.revokeById(oldest.getRefreshTokenId(), user.getUserId());
                }
            }
        }
    }

    private void setRefreshTokenCookie(HttpServletResponse response, String token, long maxAge) {
        ResponseCookie cookie = ResponseCookie.from("refresh_token", token)
                .secure(refreshCookieSecure)
                .httpOnly(true)
                .sameSite("Lax")
                .path("/")
                .maxAge(maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void setDeviceIdCookie(HttpServletResponse response, String deviceId) {
        ResponseCookie cookie = ResponseCookie.from(RequestMetadataResolver.DEVICE_ID_COOKIE, deviceId)
                .secure(refreshCookieSecure)
                .httpOnly(true)
                .sameSite("Lax")
                .path("/")
                .maxAge(DEVICE_COOKIE_MAX_AGE_SECONDS)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
