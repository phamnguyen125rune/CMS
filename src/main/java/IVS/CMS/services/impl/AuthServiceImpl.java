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
import IVS.CMS.config.LoginSecurityConfig;
import IVS.CMS.domain.RefreshToken;
import IVS.CMS.domain.User;
import IVS.CMS.repositories.RefreshTokenRepository;
import IVS.CMS.repositories.UserRepository;
import IVS.CMS.security.SecurityService;
import IVS.CMS.services.AuthService;
import IVS.CMS.services.AuthTokenService;
import IVS.CMS.services.OAuthLoginTicketService;
import IVS.CMS.services.SecuritySettingsService;
import IVS.CMS.services.SessionEventService;
import IVS.CMS.services.UserService;
import IVS.CMS.services.dto.security.SecuritySettingsDTO.LockoutSettings;
import IVS.CMS.services.dto.request.ReqLoginDTO;
import IVS.CMS.services.dto.response.ResLoginDTO;
import IVS.CMS.services.error.BadRequestException;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final AuthenticationManager authenticationManager;
    private final SecurityService securityService;
    private final AuthTokenService authTokenService;
    private final OAuthLoginTicketService oauthLoginTicketService;
    private final UserService userService;
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final SessionEventService sessionEventService;
    private final LoginSecurityConfig loginSecurityConfig;
    private final ApplicationEventPublisher eventPublisher;
    private final SecuritySettingsService securitySettingsService;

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
        ResLoginDTO result = authTokenService.issueTokens(currentUser, response);
        eventPublisher.publishEvent(new AuditLogEvent(
                currentUser.getUserId(),
                "AUTH",
                currentUser.getUserId(),
                "LOGIN_SUCCESS",
                Map.of("loginId", loginDTO.getLoginId()),
                Map.of("userId", currentUser.getUserId(), "email", currentUser.getEmail()),
                200));
        return result;
    }

    @Override
    @Transactional
    public ResLoginDTO exchangeOAuthCode(String code, HttpServletResponse response) {
        long userId = oauthLoginTicketService.consumeTicket(code);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BadRequestException("Tài khoản Google không còn tồn tại"));
        ensureLoginAllowed(user);
        ResLoginDTO result = authTokenService.issueTokens(user, response);
        eventPublisher.publishEvent(new AuditLogEvent(
                user.getUserId(),
                "AUTH",
                user.getUserId(),
                "OAUTH_LOGIN_SUCCESS",
                Map.of("provider", "google"),
                Map.of("userId", user.getUserId(), "email", user.getEmail()),
                200));
        return result;
    }

    @Override
    @Transactional
    public ResLoginDTO refresh(String refreshToken, HttpServletResponse response) {
        if (refreshToken == null || "abc".equals(refreshToken)) {
            throw new BadRequestException("Bạn không có Refresh token ở cookie");
        }

        Jwt decodedToken = securityService.checkValidRefreshToken(refreshToken);
        String email = decodedToken.getSubject();

        RefreshToken tokenInDb = refreshTokenRepository.findByTokenAndEmail(refreshToken, email)
                .orElseThrow(() -> new BadRequestException("Refresh token không tồn tại hoặc đã thu hồi"));

        if (tokenInDb.getExpiredAt().isBefore(LocalDateTime.now())) {
            refreshTokenRepository.deleteByUserId(tokenInDb.getUserId());
            throw new BadRequestException("Refresh token đã hết hạn");
        }

        User currentUser = userService.handleGetUserByEmailOrEmployeeCode(email);
        if (currentUser == null || currentUser.getDeletedAt() != null
                || !Boolean.TRUE.equals(currentUser.getIsActive())) {
            throw new BadRequestException("Tài khoản không tồn tại hoặc đã bị khóa");
        }

        return authTokenService.issueTokens(currentUser, response);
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
        String loginId = SecurityService.getCurrentUserLogin().orElse("");
        if (loginId.isEmpty()) {
            throw new BadRequestException("Access Token không hợp lệ");
        }
        User currentUser = userService.handleGetUserByEmailOrEmployeeCode(loginId);
        Long userId = currentUser != null ? currentUser.getUserId() : null;
        if (currentUser != null) {
            refreshTokenRepository.deleteByUserId(currentUser.getUserId());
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
