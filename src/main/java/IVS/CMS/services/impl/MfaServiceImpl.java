package IVS.CMS.services.impl;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import IVS.CMS.audit.events.AuditLogEvent;
import IVS.CMS.domain.RoleSecurityPolicy;
import IVS.CMS.domain.User;
import IVS.CMS.domain.UserMfaMethod;
import IVS.CMS.repositories.MfaRepository;
import IVS.CMS.repositories.SecuritySettingsRepository;
import IVS.CMS.repositories.UserRepository;
import IVS.CMS.security.SecurityService;
import IVS.CMS.services.AuthOtpService;
import IVS.CMS.services.AuthTokenService;
import IVS.CMS.services.MfaService;
import IVS.CMS.services.SecuritySettingsService;
import IVS.CMS.services.dto.response.ResLoginDTO;
import IVS.CMS.services.dto.security.MfaDTOs;
import IVS.CMS.services.dto.security.SecuritySettingsDTO.MfaSettings;
import IVS.CMS.services.error.BadRequestException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Service
public class MfaServiceImpl implements MfaService {

    private static final String EMAIL_OTP_MARKER = "EMAIL_OTP";

    private static final class ChallengeState {
        final AtomicInteger failures = new AtomicInteger(0);
        volatile boolean burned;
        final Instant expiresAt;

        ChallengeState(Instant expiresAt) {
            this.expiresAt = expiresAt;
        }
    }

    private final ConcurrentHashMap<String, ChallengeState> challengeStates = new ConcurrentHashMap<>();

    private final MfaRepository mfaRepository;
    private final SecuritySettingsService securitySettingsService;
    private final SecuritySettingsRepository securitySettingsRepository;
    private final AuthOtpService authOtpService;
    private final UserRepository userRepository;
    private final SecurityService securityService;
    private final AuthTokenService authTokenService;
    private final ApplicationEventPublisher eventPublisher;

    public MfaServiceImpl(
            MfaRepository mfaRepository,
            SecuritySettingsService securitySettingsService,
            SecuritySettingsRepository securitySettingsRepository,
            AuthOtpService authOtpService,
            UserRepository userRepository,
            SecurityService securityService,
            AuthTokenService authTokenService,
            ApplicationEventPublisher eventPublisher) {
        this.mfaRepository = mfaRepository;
        this.securitySettingsService = securitySettingsService;
        this.securitySettingsRepository = securitySettingsRepository;
        this.authOtpService = authOtpService;
        this.userRepository = userRepository;
        this.securityService = securityService;
        this.authTokenService = authTokenService;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public LoginMfaEvaluation evaluateLoginMfa(User user) {
        MfaSettings settings = securitySettingsService.getMfaSettings();
        if (!settings.isEnabled() || !authOtpService.isMailConfigured() || user == null || user.getUserId() == null) {
            return new LoginMfaEvaluation(LoginMfaDecision.NONE, null);
        }

        Optional<UserMfaMethod> methodOpt = mfaRepository.findTotpMethodByUserId(user.getUserId());
        if (methodOpt.isPresent() && methodOpt.get().isVerified()) {
            return new LoginMfaEvaluation(LoginMfaDecision.VERIFY, null);
        }

        if (user.getRoleId() == null) {
            return new LoginMfaEvaluation(LoginMfaDecision.NONE, null);
        }
        RoleSecurityPolicy policy = securitySettingsRepository.findRolePolicyByRoleId(user.getRoleId()).orElse(null);
        String mode = policy != null && policy.getMfaMode() != null ? policy.getMfaMode() : "OFF";
        if (!"REQUIRED".equalsIgnoreCase(mode)) {
            return new LoginMfaEvaluation(LoginMfaDecision.NONE, null);
        }

        int graceDays = settings.getGracePeriodDays();
        if (graceDays <= 0) {
            return new LoginMfaEvaluation(LoginMfaDecision.SETUP_REQUIRED, null);
        }

        LocalDateTime anchor = resolveGraceAnchor(user, policy);
        LocalDateTime deadline = anchor.plusDays(graceDays);
        if (LocalDateTime.now().isAfter(deadline)) {
            return new LoginMfaEvaluation(LoginMfaDecision.SETUP_REQUIRED, deadline);
        }
        return new LoginMfaEvaluation(LoginMfaDecision.GRACE_PERIOD, deadline);
    }

    @Override
    public void sendChallengeOtp(User user) {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            throw new BadRequestException("Tài khoản chưa có email để nhận mã xác thực 2 lớp");
        }
        authOtpService.sendMfaEmailOtp(user.getEmail());
    }

    @Override
    public void resendChallengeOtp(String mfaTicket) {
        TicketResolution resolved = resolveUserFromTicketWithState(mfaTicket, "verify");
        authOtpService.sendMfaEmailOtp(resolved.user().getEmail());
    }

    @Override
    public MfaDTOs.StatusResponse getCurrentUserStatus() {
        User user = requireCurrentUser();
        MfaSettings settings = securitySettingsService.getMfaSettings();
        Optional<UserMfaMethod> methodOpt = mfaRepository.findTotpMethodByUserId(user.getUserId());
        boolean verified = methodOpt.isPresent() && methodOpt.get().isVerified();

        RoleSecurityPolicy policy = user.getRoleId() != null
                ? securitySettingsRepository.findRolePolicyByRoleId(user.getRoleId()).orElse(null)
                : null;
        String roleMode = policy != null && policy.getMfaMode() != null ? policy.getMfaMode() : "OFF";

        LocalDateTime graceDeadline = null;
        if (!verified && settings.isEnabled() && "REQUIRED".equalsIgnoreCase(roleMode) && settings.getGracePeriodDays() > 0) {
            graceDeadline = resolveGraceAnchor(user, policy).plusDays(settings.getGracePeriodDays());
        }

        return MfaDTOs.StatusResponse.builder()
                .globalEnabled(settings.isEnabled())
                .totpKeyConfigured(authOtpService.isMailConfigured())
                .enabled(verified)
                .roleMfaMode(roleMode)
                .recoveryCodesEnabled(false)
                .remainingRecoveryCodes(0)
                .verifiedAt(verified ? methodOpt.get().getVerifiedAt() : null)
                .graceDeadline(graceDeadline)
                .build();
    }

    @Override
    @Transactional
    public MfaDTOs.SetupResponse beginSetupForCurrentUser() {
        User user = requireCurrentUser();
        return beginSetup(user, user.getUserId());
    }

    @Override
    @Transactional
    public MfaDTOs.RecoveryCodesResponse confirmSetupForCurrentUser(String code) {
        User user = requireCurrentUser();
        confirmSetup(user, code, user.getUserId());
        return MfaDTOs.RecoveryCodesResponse.builder().recoveryCodes(List.of()).build();
    }

    @Override
    @Transactional
    public void disableForCurrentUser(String code) {
        User user = requireCurrentUser();
        MfaSettings settings = securitySettingsService.getMfaSettings();
        mfaRepository.findTotpMethodByUserId(user.getUserId())
                .filter(UserMfaMethod::isVerified)
                .orElseThrow(() -> new BadRequestException("Tài khoản chưa bật xác thực 2 lớp (2FA)"));

        if (settings.isEnabled() && user.getRoleId() != null) {
            RoleSecurityPolicy policy = securitySettingsRepository.findRolePolicyByRoleId(user.getRoleId()).orElse(null);
            if (policy != null && "REQUIRED".equalsIgnoreCase(policy.getMfaMode())) {
                throw new BadRequestException("Vai trò hiện tại bắt buộc bật 2FA nên không thể tắt.");
            }
        }

        if (code != null && !code.isBlank()) {
            authOtpService.verifyMfaEmailOtp(user.getEmail(), code);
        }

        mfaRepository.deleteRecoveryCodesByUserId(user.getUserId());
        mfaRepository.deleteAllMethodsByUserId(user.getUserId());

        eventPublisher.publishEvent(new AuditLogEvent(
                user.getUserId(),
                "MFA",
                user.getUserId(),
                "MFA_DISABLED",
                Map.of("userId", user.getUserId()),
                Map.of("enabled", false),
                200));
    }

    @Override
    @Transactional
    public MfaDTOs.RecoveryCodesResponse regenerateRecoveryCodesForCurrentUser(String code) {
        throw new BadRequestException("Xác thực 2 lớp qua Email không sử dụng mã khôi phục.");
    }

    @Override
    @Transactional
    public ResLoginDTO verifyChallenge(
            String mfaTicket,
            String code,
            HttpServletRequest request,
            HttpServletResponse response) {
        TicketResolution resolved = resolveUserFromTicketWithState(mfaTicket, "verify");
        User user = resolved.user();
        mfaRepository.findTotpMethodByUserId(user.getUserId())
                .filter(UserMfaMethod::isVerified)
                .orElseThrow(() -> new BadRequestException("Tài khoản chưa hoàn tất thiết lập 2FA"));

        try {
            authOtpService.verifyMfaEmailOtp(user.getEmail(), code);
        } catch (BadRequestException ex) {
            int maxAttempts = Math.max(3, securitySettingsService.getMfaSettings().getMaxChallengeAttempts());
            int failed = resolved.state().failures.incrementAndGet();
            if (failed >= maxAttempts) {
                resolved.state().burned = true;
                eventPublisher.publishEvent(new AuditLogEvent(
                        user.getUserId(),
                        "AUTH",
                        user.getUserId(),
                        "MFA_CHALLENGE_LOCKED",
                        Map.of("email", user.getEmail()),
                        Map.of("failedAttempts", failed),
                        429));
                throw new BadRequestException(
                        "Bạn đã nhập sai mã 2FA quá " + maxAttempts + " lần. Vui lòng đăng nhập lại.");
            }
            eventPublisher.publishEvent(new AuditLogEvent(
                    user.getUserId(),
                    "AUTH",
                    user.getUserId(),
                    "MFA_LOGIN_FAILED",
                    Map.of("email", user.getEmail()),
                    Map.of("reason", "INVALID_MFA_EMAIL_OTP", "failedAttempts", failed, "remaining", maxAttempts - failed),
                    401));
            throw new BadRequestException(
                    ex.getMessage() + " (còn " + (maxAttempts - failed) + " lần thử)");
        }

        resolved.state().burned = true;
        ResLoginDTO result = authTokenService.issueTokens(user, request, response, null);
        eventPublisher.publishEvent(new AuditLogEvent(
                user.getUserId(),
                "AUTH",
                user.getUserId(),
                "MFA_LOGIN_SUCCESS",
                Map.of("email", user.getEmail(), "method", "EMAIL_OTP"),
                Map.of("userId", user.getUserId()),
                200));
        return result;
    }

    @Override
    @Transactional
    public MfaDTOs.SetupResponse beginSetupWithTicket(String mfaTicket) {
        User user = resolveUserFromTicketWithState(mfaTicket, "setup").user();
        return beginSetup(user, user.getUserId());
    }

    @Override
    @Transactional
    public ResLoginDTO confirmSetupWithTicket(
            String mfaTicket,
            String code,
            HttpServletRequest request,
            HttpServletResponse response) {
        TicketResolution resolved = resolveUserFromTicketWithState(mfaTicket, "setup");
        User user = resolved.user();
        try {
            confirmSetup(user, code, user.getUserId());
        } catch (BadRequestException ex) {
            int maxAttempts = Math.max(3, securitySettingsService.getMfaSettings().getMaxChallengeAttempts());
            int failed = resolved.state().failures.incrementAndGet();
            if (failed >= maxAttempts) {
                resolved.state().burned = true;
                throw new BadRequestException(
                        "Bạn đã nhập sai mã xác thực quá " + maxAttempts + " lần. Vui lòng đăng nhập lại.");
            }
            throw ex;
        }
        resolved.state().burned = true;
        ResLoginDTO result = authTokenService.issueTokens(user, request, response, null);
        eventPublisher.publishEvent(new AuditLogEvent(
                user.getUserId(),
                "AUTH",
                user.getUserId(),
                "MFA_ENROLL_LOGIN_SUCCESS",
                Map.of("email", user.getEmail(), "method", "EMAIL_OTP"),
                Map.of("userId", user.getUserId()),
                200));
        return result;
    }

    private MfaDTOs.SetupResponse beginSetup(User user, Long actorId) {
        if (!authOtpService.isMailConfigured()) {
            throw new BadRequestException("Hệ thống chưa cấu hình Gmail SMTP để gửi mã xác thực.");
        }
        mfaRepository.upsertTotpMethod(user.getUserId(), EMAIL_OTP_MARKER, false, actorId);
        authOtpService.sendMfaEmailOtp(user.getEmail());

        return MfaDTOs.SetupResponse.builder()
                .secret(maskEmail(user.getEmail()))
                .otpauthUri("")
                .issuer(EMAIL_OTP_MARKER)
                .build();
    }

    private void confirmSetup(User user, String code, Long actorId) {
        mfaRepository.findTotpMethodByUserId(user.getUserId())
                .orElseThrow(() -> new BadRequestException("Vui lòng bấm gửi mã xác thực trước khi xác nhận"));

        authOtpService.verifyMfaEmailOtp(user.getEmail(), code);
        mfaRepository.markTotpVerified(user.getUserId(), actorId);
        mfaRepository.deleteRecoveryCodesByUserId(user.getUserId());

        eventPublisher.publishEvent(new AuditLogEvent(
                user.getUserId(),
                "MFA",
                user.getUserId(),
                "MFA_ENABLED",
                Map.of("userId", user.getUserId()),
                Map.of("method", EMAIL_OTP_MARKER),
                200));
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "email đã đăng ký";
        }
        String[] parts = email.split("@", 2);
        String name = parts[0];
        String maskedName = name.length() <= 2
                ? name.charAt(0) + "***"
                : name.substring(0, 2) + "***";
        return maskedName + "@" + parts[1];
    }

    private record TicketResolution(User user, ChallengeState state) {
    }

    private TicketResolution resolveUserFromTicketWithState(String mfaTicket, String expectedPurpose) {
        if (mfaTicket == null || mfaTicket.isBlank()) {
            throw new BadRequestException("Thiếu mã phiên xác thực 2FA");
        }
        cleanupExpiredChallengeStates();
        Jwt jwt;
        try {
            jwt = securityService.checkValidMfaChallengeToken(mfaTicket, expectedPurpose);
        } catch (RuntimeException ex) {
            throw new BadRequestException("Phiên xác thực 2FA đã hết hạn hoặc không hợp lệ. Vui lòng đăng nhập lại.");
        }
        String ticketId = jwt.getId();
        if (ticketId == null || ticketId.isBlank()) {
            throw new BadRequestException("Phiên xác thực 2FA không hợp lệ. Vui lòng đăng nhập lại.");
        }
        Instant expiresAt = jwt.getExpiresAt() != null ? jwt.getExpiresAt() : Instant.now().plusSeconds(300);
        ChallengeState state = challengeStates.computeIfAbsent(ticketId, ignored -> new ChallengeState(expiresAt));
        if (state.burned) {
            throw new BadRequestException("Phiên xác thực 2FA đã được sử dụng hoặc bị hủy. Vui lòng đăng nhập lại.");
        }
        Object userIdObj = jwt.getClaim("user_id");
        if (!(userIdObj instanceof Number number)) {
            throw new BadRequestException("Phiên xác thực 2FA không hợp lệ");
        }
        User user = userRepository.findById(number.longValue())
                .orElseThrow(() -> new BadRequestException("Tài khoản không còn tồn tại"));
        if (user.getDeletedAt() != null || !Boolean.TRUE.equals(user.getIsActive())) {
            throw new BadRequestException("Tài khoản đã bị khóa");
        }
        return new TicketResolution(user, state);
    }

    private void cleanupExpiredChallengeStates() {
        Instant now = Instant.now();
        challengeStates.entrySet().removeIf(entry -> entry.getValue().expiresAt.isBefore(now));
    }

    private User requireCurrentUser() {
        long userId = SecurityService.getCurrentUserId()
                .orElseThrow(() -> new BadRequestException("Bạn chưa đăng nhập"));
        return userRepository.findById(userId)
                .orElseThrow(() -> new BadRequestException("Không tìm thấy tài khoản hiện tại"));
    }

    private LocalDateTime resolveGraceAnchor(User user, RoleSecurityPolicy policy) {
        LocalDateTime userCreated = user.getCreatedAt();
        LocalDateTime policyUpdated = policy != null ? policy.getUpdatedAt() : null;
        if (userCreated == null && policyUpdated == null) {
            return LocalDateTime.now();
        }
        if (userCreated == null) {
            return policyUpdated;
        }
        if (policyUpdated == null) {
            return userCreated;
        }
        return policyUpdated.isAfter(userCreated) ? policyUpdated : userCreated;
    }
}
