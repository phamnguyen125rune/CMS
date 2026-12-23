package IVS.CMS.services.impl;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import IVS.CMS.domain.RefreshToken;
import IVS.CMS.domain.User;
import IVS.CMS.repositories.RefreshTokenRepository;
import IVS.CMS.security.SecurityService;
import IVS.CMS.services.AuthTokenService;
import IVS.CMS.services.SecuritySettingsService;
import IVS.CMS.services.dto.response.ResLoginDTO;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthTokenServiceImpl implements AuthTokenService {

    @Value("${CMS.jwt.access-token-validity-in-seconds:86400}")
    private long accessTokenExpiration;

    @Value("${CMS.jwt.refresh-token-validity-in-seconds}")
    private long refreshTokenExpiration;

    @Value("${CMS.auth.refresh-cookie-secure}")
    private boolean refreshCookieSecure;

    private final SecurityService securityService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final SecuritySettingsService securitySettingsService;

    @Override
    @Transactional
    public ResLoginDTO issueTokens(User user, HttpServletResponse response) {
        ResLoginDTO.UserLogin userLogin = new ResLoginDTO.UserLogin(
                user.getUserId(),
                user.getEmail(),
                user.getEmployeeCode(),
                user.getFullName(),
                user.getAvatarUrl());

        String accessToken = securityService.createAccessToken(userLogin);
        String refreshToken = securityService.createRefreshToken(userLogin);

        refreshTokenRepository.deleteByUserId(user.getUserId());

        long refreshSeconds = securitySettingsService.getSessionSettings().getRefreshTokenDays() * 86400L;
        long effectiveRefreshExpiration = refreshSeconds > 0 ? refreshSeconds : refreshTokenExpiration;

        RefreshToken storedRefreshToken = new RefreshToken();
        storedRefreshToken.setUserId(user.getUserId());
        storedRefreshToken.setToken(refreshToken);
        storedRefreshToken.setExpiredAt(LocalDateTime.now().plusSeconds(effectiveRefreshExpiration));
        refreshTokenRepository.save(storedRefreshToken);

        setRefreshTokenCookie(response, refreshToken, effectiveRefreshExpiration);

        long accessSeconds = securitySettingsService.getSessionSettings().getAccessTokenMinutes() * 60L;
        long effectiveAccessExpiration = accessSeconds > 0 ? accessSeconds : accessTokenExpiration;

        ResLoginDTO result = new ResLoginDTO();
        result.setUser(userLogin);
        result.setAccessToken(accessToken);
        result.setExpiresIn(effectiveAccessExpiration);
        return result;
    }

    @Override
    public void clearRefreshTokenCookie(HttpServletResponse response) {
        setRefreshTokenCookie(response, "", 0);
    }

    private void setRefreshTokenCookie(HttpServletResponse response, String token, long maxAge) {
        ResponseCookie cookie = ResponseCookie.from("refresh_token", token)
                .secure(refreshCookieSecure)
                .httpOnly(true)
                .sameSite("Strict")
                .path("/")
                .maxAge(maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
