package IVS.CMS.services.impl;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import IVS.CMS.audit.events.AuditLogEvent;
import IVS.CMS.domain.RefreshToken;
import IVS.CMS.domain.User;
import IVS.CMS.repositories.RefreshTokenRepository;
import IVS.CMS.repositories.UserRepository;
import IVS.CMS.security.RequestMetadataResolver;
import IVS.CMS.security.SecurityService;
import IVS.CMS.services.AuthService;
import IVS.CMS.services.AuthTokenService;
import IVS.CMS.services.MfaService;
import IVS.CMS.services.MfaService.LoginMfaDecision;
import IVS.CMS.services.MfaService.LoginMfaEvaluation;
import IVS.CMS.services.OAuthLoginTicketService;
import IVS.CMS.services.SecuritySettingsService;
import IVS.CMS.services.SessionEventService;
import IVS.CMS.services.UserService;
import IVS.CMS.services.dto.request.ReqLoginDTO;
import IVS.CMS.services.dto.response.ResLoginDTO;
import IVS.CMS.services.dto.security.SecuritySettingsDTO.LockoutSettings;
import IVS.CMS.services.error.BadRequestException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Service
public class AuthServiceImpl implements AuthService {

    private final AuthenticationManager authenticationManager;
    private final SecurityService securityService;
    private final AuthTokenService authTokenService;
    private final OAuthLoginTicketService oauthLoginTicketService;
    private final UserService userService;
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final SessionEventService sessionEventService;
    private final ApplicationEventPublisher eventPublisher;
    private final SecuritySettingsService securitySettingsService;
    private final MfaService mfaService;

    public AuthServiceImpl(
            AuthenticationManager authenticationManager,
            SecurityService securityService,
            AuthTokenService authTokenService,
            OAuthLoginTicketService oauthLoginTicketService,
            UserService userService,
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            SessionEventService sessionEventService,
            ApplicationEventPublisher eventPublisher,
            SecuritySettingsService securitySettingsService,
            MfaService mfaService) {
        this.authenticationManager = authenticationManager;
        this.securityService = securityService;
        this.authTokenService = authTokenService;
        this.oauthLoginTicketService = oauthLoginTicketService;
        this.userService = userService;
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.sessionEventService = sessionEventService;
        this.eventPublisher = eventPublisher;
        this.securitySettingsService = securitySettingsService;
        this.mfaService = mfaService;
    }

    @Override
    @Transactional
    public ResLoginDTO login(ReqLoginDTO loginDTO, HttpServletResponse response) {
        User loginUser = userRepository.findByEmailOrEmployeeCodeIncludeDeleted(loginDTO.getLoginId());
        ensureLoginAllowed(loginUser);

        UsernamePasswordAuthenticationToken authenticationToken = new UsernamePasswordAuthenticationToken(
                loginDTO.getLoginId(), loginDTO.getPassword());

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(authenticationToken);
        } catch (BadCredentialsException ex) {
            throw new BadRequestException(recordFailedLogin(loginUser, loginDTO.getLoginId()));
        }

        SecurityContextHolder.getContext().setAuthentication(authentication);
        User currentUser = userService.handleGetUserByEmailOrEmployeeCode(loginDTO.getLoginId());

        if (currentUser == null) {
            throw new BadRequestException("Thông tin đăng nhập không hợp lệ");
        }

        userRepository.clearLoginFailures(currentUser.getUserId());
        ResLoginDTO result = finalizeLoginWithMfa(currentUser, response);
        if (!Boolean.TRUE.equals(result.getMfaRequired()) && !Boolean.TRUE.equals(result.getMfaSetupRequired())) {
            eventPublisher.publishEvent(new AuditLogEvent(
                    currentUser.getUserId(),
                    "AUTH",
                    currentUser.getUserId(),
                    "LOGIN_SUCCESS",
                    Map.of("loginId", loginDTO.getLoginId()),
                    Map.of("userId", currentUser.getUserId(), "email", currentUser.getEmail()),
                    200));
        }
        return result;
    }

    @Override
    @Transactional
    public ResLoginDTO exchangeOAuthCode(String code, HttpServletResponse response) {
        long userId = oauthLoginTicketService.consumeTicket(code);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BadRequestException("Tài khoản Google không còn tồn tại"));
        ensureLoginAllowed(user);
        ResLoginDTO result = finalizeLoginWithMfa(user, response);
        if (!Boolean.TRUE.equals(result.getMfaRequired()) && !Boolean.TRUE.equals(result.getMfaSetupRequired())) {
            eventPublisher.publishEvent(new AuditLogEvent(
                    user.getUserId(),
                    "AUTH",
                    user.getUserId(),
                    "OAUTH_LOGIN_SUCCESS",
                    Map.of("provider", "google"),
                    Map.of("userId", user.getUserId(), "email", user.getEmail()),
                    200));
        }
        return result;
    }

    @Override
    @Transactional
    public ResLoginDTO refresh(String refreshToken, HttpServletResponse response) {
        return refresh(refreshToken, RequestMetadataResolver.currentRequest(), response);
    }

    @Override
    @Transactional
    public ResLoginDTO refresh(String refreshToken, HttpServletRequest request, HttpServletResponse response) {
        if (refreshToken == null || "abc".equals(refreshToken)) {
            throw new BadRequestException("Bạn không có Refresh token ở cookie");
        }

        Jwt decodedToken;
        try {
            decodedToken = securityService.checkValidRefreshToken(refreshToken);
        } catch (RuntimeException ex) {
            authTokenService.clearRefreshTokenCookie(response);
            throw new BadRequestException("Refresh Token không hợp lệ hoặc đã hết hạn");
        }
        String email = decodedToken.getSubject();

        RefreshToken tokenInDb = refreshTokenRepository.findByTokenAndEmail(refreshToken, email)
                .orElseThrow(() -> {
                    authTokenService.clearRefreshTokenCookie(response);
                    return new BadRequestException("Refresh token không tồn tại hoặc đã thu hồi");
                });

        if (tokenInDb.getRevokedAt() != null) {
            var sessionSettings = securitySettingsService.getSessionSettings();
            int graceSeconds = Math.max(0, sessionSettings.getRefreshGraceSeconds());
            boolean withinGrace = tokenInDb.getReplacedById() != null
                    && graceSeconds > 0
                    && tokenInDb.getRevokedAt().plusSeconds(graceSeconds).isAfter(LocalDateTime.now());

            if (withinGrace) {
                User graceUser = userService.handleGetUserByEmailOrEmployeeCode(email);
                if (graceUser == null || graceUser.getDeletedAt() != null
                        || !Boolean.TRUE.equals(graceUser.getIsActive())) {
                    authTokenService.clearRefreshTokenCookie(response);
                    throw new BadRequestException("Tài khoản không tồn tại hoặc đã bị khóa");
                }
                return authTokenService.rotateTokens(graceUser, tokenInDb, request, response);
            }

            if (sessionSettings.isReuseDetectionEnabled()) {
                refreshTokenRepository.revokeFamily(tokenInDb.getTokenFamilyId(), tokenInDb.getUserId());
                authTokenService.clearRefreshTokenCookie(response);
                eventPublisher.publishEvent(new AuditLogEvent(
                        tokenInDb.getUserId(),
                        "AUTH",
                        tokenInDb.getUserId(),
                        "TOKEN_REUSE_DETECTED",
                        Map.of("tokenFamilyId", tokenInDb.getTokenFamilyId() != null ? tokenInDb.getTokenFamilyId() : ""),
                        Map.of("revokedFamily", true),
                        401));
                throw new BadRequestException("Phát hiện sử dụng lại Refresh Token. Toàn bộ phiên trên thiết bị này đã bị thu hồi.");
            }

            authTokenService.clearRefreshTokenCookie(response);
            throw new BadRequestException("Refresh token đã được làm mới hoặc đã thu hồi");
        }

        if (tokenInDb.getExpiredAt() != null && tokenInDb.getExpiredAt().isBefore(LocalDateTime.now())) {
            if (tokenInDb.getRefreshTokenId() != null) {
                refreshTokenRepository.revokeById(tokenInDb.getRefreshTokenId(), tokenInDb.getUserId());
            }
            authTokenService.clearRefreshTokenCookie(response);
            throw new BadRequestException("Refresh token đã hết hạn");
        }

        User currentUser = userService.handleGetUserByEmailOrEmployeeCode(email);
        if (currentUser == null || currentUser.getDeletedAt() != null
                || !Boolean.TRUE.equals(currentUser.getIsActive())) {
            authTokenService.clearRefreshTokenCookie(response);
            throw new BadRequestException("Tài khoản không tồn tại hoặc đã bị khóa");
        }

        return authTokenService.rotateTokens(currentUser, tokenInDb, request, response);
    }

    @Override
    public ResLoginDTO.UserGetAccount getAccount() {
        String loginId = SecurityService.getCurrentUserLogin().orElse("");
        User currentUser = userService.handleGetUserByEmailOrEmployeeCode(loginId);
        ResLoginDTO.UserGetAccount userGetAccount = new ResLoginDTO.UserGetAccount();
        if (currentUser != null) {
            userGetAccount.setUser(new ResLoginDTO.UserLogin(
                    currentUser.getUserId(),
                    currentUser.getEmail(),
                    currentUser.getEmployeeCode(),
                    currentUser.getFullName(),
                    currentUser.getAvatarUrl()));
        }
        return userGetAccount;
    }

    @Override
    @Transactional
    public void logout(HttpServletResponse response) {
        logout(RequestMetadataResolver.currentRequest(), null, response);
    }

    @Override
    @Transactional
    public void logout(HttpServletRequest request, String refreshTokenCookie, HttpServletResponse response) {
        String loginId = SecurityService.getCurrentUserLogin().orElse("");
        if (loginId.isEmpty()) {
            throw new BadRequestException("Access Token không hợp lệ");
        }
        User currentUser = userService.handleGetUserByEmailOrEmployeeCode(loginId);
        Long userId = currentUser != null ? currentUser.getUserId() : null;
        if (currentUser != null) {
            String normalizedCookie = refreshTokenCookie != null && !"abc".equals(refreshTokenCookie)
                    ? refreshTokenCookie
                    : null;
            if (normalizedCookie != null) {
                refreshTokenRepository.findByTokenAndEmail(normalizedCookie, currentUser.getEmail())
                        .ifPresent(token -> refreshTokenRepository.revokeById(token.getRefreshTokenId(), userId));
            } else {
                String deviceId = RequestMetadataResolver.resolveDeviceId(request);
                if (deviceId != null) {
                    refreshTokenRepository.findActiveByUserId(userId).stream()
                            .filter(rt -> deviceId.equals(rt.getDeviceId()))
                            .forEach(rt -> refreshTokenRepository.revokeById(rt.getRefreshTokenId(), userId));
                } else {
                    refreshTokenRepository.deleteByUserId(userId);
                }
            }
        }
        authTokenService.clearRefreshTokenCookie(response);
        eventPublisher.publishEvent(new AuditLogEvent(
                userId,
                "AUTH",
                userId != null ? userId : 0L,
                "LOGOUT",
                Map.of("loginId", loginId),
                Map.of("message", "Đăng xuất thành công"),
                200));
    }

    private ResLoginDTO finalizeLoginWithMfa(User user, HttpServletResponse response) {
        LoginMfaEvaluation eval = mfaService.evaluateLoginMfa(user);
        if (eval.decision() == LoginMfaDecision.VERIFY) {
            mfaService.sendChallengeOtp(user);
            ResLoginDTO challenge = new ResLoginDTO();
            challenge.setMfaRequired(true);
            challenge.setMfaTicket(securityService.createMfaChallengeToken(user.getUserId(), user.getEmail(), "verify"));
            return challenge;
        }
        if (eval.decision() == LoginMfaDecision.SETUP_REQUIRED) {
            ResLoginDTO challenge = new ResLoginDTO();
            challenge.setMfaSetupRequired(true);
            challenge.setMfaTicket(securityService.createMfaChallengeToken(user.getUserId(), user.getEmail(), "setup"));
            return challenge;
        }
        ResLoginDTO result = authTokenService.issueTokens(user, response);
        if (eval.decision() == LoginMfaDecision.GRACE_PERIOD) {
            result.setMfaSetupRecommended(true);
            result.setMfaGraceDeadline(eval.graceDeadline());
        }
        return result;
    }

    private void ensureLoginAllowed(User user) {
        if (user == null) {
            return;
        }
        if (user.getDeletedAt() != null || !Boolean.TRUE.equals(user.getIsActive())) {
            throw new BadRequestException("Tài khoản đã bị khóa. Vui lòng liên hệ quản trị viên.");
        }
        LockoutSettings lockout = securitySettingsService.getLockoutSettings();
        if (!lockout.isEnabled()) {
            return;
        }
        LocalDateTime lockedUntil = user.getLockedUntil();
        if (lockedUntil == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(lockedUntil)) {
            long remainingMinutes = Math.max(1, ChronoUnit.MINUTES.between(now, lockedUntil) + 1);
            throw new BadRequestException("Tài khoản đang bị tạm khóa. Vui lòng thử lại sau "
                    + remainingMinutes + " phút hoặc bấm Quên mật khẩu.");
        }
        userRepository.clearLoginFailures(user.getUserId());
    }

    private String recordFailedLogin(User user, String loginId) {
        if (user == null) {
            eventPublisher.publishEvent(new AuditLogEvent(
                    null,
                    "AUTH",
                    0L,
                    "LOGIN_FAILED",
                    Map.of("loginId", loginId != null ? loginId : ""),
                    Map.of("reason", "UNKNOWN_ACCOUNT"),
                    401));
            return "Email hoặc mật khẩu không chính xác";
        }
        LockoutSettings lockout = securitySettingsService.getLockoutSettings();
        if (!lockout.isEnabled()) {
            eventPublisher.publishEvent(new AuditLogEvent(
                    user.getUserId(),
                    "AUTH",
                    user.getUserId(),
                    "LOGIN_FAILED",
                    Map.of("loginId", loginId != null ? loginId : user.getEmail()),
                    Map.of("reason", "INVALID_CREDENTIALS"),
                    401));
            return "Email hoặc mật khẩu không chính xác";
        }
        int failedAttempts = (user.getFailedLoginAttempts() != null ? user.getFailedLoginAttempts() : 0) + 1;
        int remainingAttempts = lockout.getMaxAttempts() - failedAttempts;

        if (remainingAttempts <= 0) {
            int lockCount = (user.getLockCount() != null ? user.getLockCount() : 0) + 1;
            long lockMinutes = securitySettingsService.resolveLockMinutes(lockCount);
            LocalDateTime lockedUntil = LocalDateTime.now().plusMinutes(lockMinutes);

            userRepository.updateLoginSecurity(user.getUserId(), 0, lockCount, lockedUntil);
            sessionEventService.notifyAccountLocked(user.getUserId());
            eventPublisher.publishEvent(new AuditLogEvent(
                    user.getUserId(),
                    "AUTH",
                    user.getUserId(),
                    "ACCOUNT_LOCKED",
                    Map.of("loginId", loginId != null ? loginId : user.getEmail()),
                    Map.of("lockCount", lockCount, "lockMinutes", lockMinutes, "lockedUntil", lockedUntil),
                    423));

            return "Bạn đã nhập sai mật khẩu quá nhiều lần. Tài khoản bị khóa trong "
                    + lockMinutes + " phút.";
        }
        userRepository.updateLoginSecurity(user.getUserId(), failedAttempts,
                user.getLockCount() != null ? user.getLockCount() : 0, null);
        eventPublisher.publishEvent(new AuditLogEvent(
                user.getUserId(),
                "AUTH",
                user.getUserId(),
                "LOGIN_FAILED",
                Map.of("loginId", loginId != null ? loginId : user.getEmail()),
                Map.of("failedAttempts", failedAttempts, "remainingAttempts", remainingAttempts),
                401));
        return "Email hoặc mật khẩu không chính xác. Bạn còn " + remainingAttempts + " lần thử.";
    }
}
