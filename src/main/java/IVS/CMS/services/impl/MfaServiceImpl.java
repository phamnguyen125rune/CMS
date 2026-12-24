package IVS.CMS.services.impl;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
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
import IVS.CMS.security.SecretEncryptionService;
import IVS.CMS.security.SecurityService;
import IVS.CMS.security.TotpUtil;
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

    private static final int RECOVERY_CODE_COUNT = 8;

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
    private final SecretEncryptionService secretEncryptionService;
    private final UserRepository userRepository;
    private final SecurityService securityService;
    private final AuthTokenService authTokenService;
    private final ApplicationEventPublisher eventPublisher;

    @Value("${cms.mfa.issuer:IVS CMS}")
    private String issuer;

    public MfaServiceImpl(
            MfaRepository mfaRepository,
            SecuritySettingsService securitySettingsService,
            SecuritySettingsRepository securitySettingsRepository,
            SecretEncryptionService secretEncryptionService,
            UserRepository userRepository,
            SecurityService securityService,
            AuthTokenService authTokenService,
            ApplicationEventPublisher eventPublisher) {
        this.mfaRepository = mfaRepository;
        this.securitySettingsService = securitySettingsService;
        this.securitySettingsRepository = securitySettingsRepository;
        this.secretEncryptionService = secretEncryptionService;
        this.userRepository = userRepository;
        this.securityService = securityService;
        this.authTokenService = authTokenService;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public LoginMfaEvaluation evaluateLoginMfa(User user) {
        MfaSettings settings = securitySettingsService.getMfaSettings();
        if (!settings.isEnabled() || !secretEncryptionService.isConfigured() || user == null || user.getUserId() == null) {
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
                .totpKeyConfigured(secretEncryptionService.isConfigured())
                .enabled(verified)
                .roleMfaMode(roleMode)
                .recoveryCodesEnabled(settings.isRecoveryCodesEnabled())
                .remainingRecoveryCodes(verified ? mfaRepository.countUnusedRecoveryCodes(user.getUserId()) : 0)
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
        List<String> recoveryCodes = confirmSetup(user, code, user.getUserId());
        return MfaDTOs.RecoveryCodesResponse.builder().recoveryCodes(recoveryCodes).build();
    }

    @Override
    @Transactional
    public void disableForCurrentUser(String code) {
        User user = requireCurrentUser();
        MfaSettings settings = securitySettingsService.getMfaSettings();
        UserMfaMethod method = mfaRepository.findTotpMethodByUserId(user.getUserId())
                .filter(UserMfaMethod::isVerified)
                .orElseThrow(() -> new BadRequestException("Tài khoản chưa bật xác thực 2 lớp (2FA)"));

        if (settings.isEnabled() && user.getRoleId() != null) {
            RoleSecurityPolicy policy = securitySettingsRepository.findRolePolicyByRoleId(user.getRoleId()).orElse(null);
            if (policy != null && "REQUIRED".equalsIgnoreCase(policy.getMfaMode())) {
                throw new BadRequestException("Vai trò hiện tại bắt buộc bật 2FA nên không thể tắt.");
            }
        }

        verifyTotpOrRecovery(user.getUserId(), method, code);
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
        User user = requireCurrentUser();
        MfaSettings settings = securitySettingsService.getMfaSettings();
        if (!settings.isRecoveryCodesEnabled()) {
            throw new BadRequestException("Hệ thống đang tắt tính năng mã khôi phục 2FA");
        }
        UserMfaMethod method = mfaRepository.findTotpMethodByUserId(user.getUserId())
                .filter(UserMfaMethod::isVerified)
                .orElseThrow(() -> new BadRequestException("Tài khoản chưa bật xác thực 2 lớp (2FA)"));

        String secret = secretEncryptionService.decrypt(method.getSecretEncrypted());
        if (!TotpUtil.verifyCode(secret, code)) {
            throw new BadRequestException("Mã xác thực TOTP không hợp lệ");
        }

        List<String> newCodes = issueRecoveryCodes(user.getUserId());
        eventPublisher.publishEvent(new AuditLogEvent(
                user.getUserId(),
                "MFA",
                user.getUserId(),
                "MFA_RECOVERY_REGENERATED",
                Map.of("userId", user.getUserId()),
                Map.of("count", newCodes.size()),
                200));
        return MfaDTOs.RecoveryCodesResponse.builder().recoveryCodes(newCodes).build();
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
        UserMfaMethod method = mfaRepository.findTotpMethodByUserId(user.getUserId())
                .filter(UserMfaMethod::isVerified)
                .orElseThrow(() -> new BadRequestException("Tài khoản chưa hoàn tất thiết lập 2FA"));

        try {
            verifyTotpOrRecovery(user.getUserId(), method, code);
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
                    Map.of("reason", "INVALID_MFA_CODE", "failedAttempts", failed, "remaining", maxAttempts - failed),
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
                Map.of("email", user.getEmail()),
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
        List<String> recoveryCodes;
        try {
            recoveryCodes = confirmSetup(user, code, user.getUserId());
        } catch (BadRequestException ex) {
            int maxAttempts = Math.max(3, securitySettingsService.getMfaSettings().getMaxChallengeAttempts());
            int failed = resolved.state().failures.incrementAndGet();
            if (failed >= maxAttempts) {
                resolved.state().burned = true;
                throw new BadRequestException(
                        "Bạn đã nhập sai mã thiết lập 2FA quá " + maxAttempts + " lần. Vui lòng đăng nhập lại.");
            }
            throw ex;
        }
        resolved.state().burned = true;
        ResLoginDTO result = authTokenService.issueTokens(user, request, response, null);
        if (!recoveryCodes.isEmpty()) {
            result.setMfaRecoveryCodes(recoveryCodes);
        }
        eventPublisher.publishEvent(new AuditLogEvent(
                user.getUserId(),
                "AUTH",
                user.getUserId(),
                "MFA_ENROLL_LOGIN_SUCCESS",
                Map.of("email", user.getEmail()),
                Map.of("userId", user.getUserId()),
                200));
        return result;
    }

    private MfaDTOs.SetupResponse beginSetup(User user, Long actorId) {
        if (!secretEncryptionService.isConfigured()) {
            throw new BadRequestException("Chưa cấu hình TOTP_ENCRYPTION_KEY trong biến môi trường .env");
        }
        String secret = TotpUtil.generateSecretBase32();
        String encrypted = secretEncryptionService.encrypt(secret);
        mfaRepository.upsertTotpMethod(user.getUserId(), encrypted, false, actorId);

        String otpauthUri = TotpUtil.buildOtpAuthUri(issuer, user.getEmail(), secret);
        return MfaDTOs.SetupResponse.builder()
                .secret(secret)
                .otpauthUri(otpauthUri)
                .issuer(issuer)
                .build();
    }

    private List<String> confirmSetup(User user, String code, Long actorId) {
        UserMfaMethod pending = mfaRepository.findTotpMethodByUserId(user.getUserId())
                .orElseThrow(() -> new BadRequestException("Vui lòng khởi tạo thiết lập 2FA trước khi xác nhận"));

        String secret = secretEncryptionService.decrypt(pending.getSecretEncrypted());
        if (!TotpUtil.verifyCode(secret, code)) {
            throw new BadRequestException("Mã xác thực 6 chữ số không đúng hoặc đã hết hạn");
        }

        mfaRepository.markTotpVerified(user.getUserId(), actorId);
        List<String> recoveryCodes = securitySettingsService.getMfaSettings().isRecoveryCodesEnabled()
                ? issueRecoveryCodes(user.getUserId())
                : List.of();

        eventPublisher.publishEvent(new AuditLogEvent(
                user.getUserId(),
                "MFA",
                user.getUserId(),
                "MFA_ENABLED",
                Map.of("userId", user.getUserId()),
                Map.of("method", "TOTP", "recoveryCodesIssued", recoveryCodes.size()),
                200));
        return recoveryCodes;
    }

    private void verifyTotpOrRecovery(long userId, UserMfaMethod method, String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            throw new BadRequestException("Vui lòng nhập mã xác thực 2FA hoặc mã khôi phục");
        }
        String trimmed = rawCode.trim();
        String secret = secretEncryptionService.decrypt(method.getSecretEncrypted());
        if (TotpUtil.verifyCode(secret, trimmed)) {
            return;
        }
        if (securitySettingsService.getMfaSettings().isRecoveryCodesEnabled()) {
            String normalized = TotpUtil.normalizeRecoveryCode(trimmed);
            if (normalized.length() == 8) {
                String hash = TotpUtil.hashRecoveryCode(normalized);
                if (mfaRepository.consumeRecoveryCode(userId, hash)) {
                    eventPublisher.publishEvent(new AuditLogEvent(
                            userId,
                            "MFA",
                            userId,
                            "MFA_RECOVERY_CODE_USED",
                            Map.of("userId", userId),
                            Map.of("remaining", mfaRepository.countUnusedRecoveryCodes(userId)),
                            200));
                    return;
                }
            }
        }
        throw new BadRequestException("Mã xác thực 2FA hoặc mã khôi phục không hợp lệ");
    }

    private List<String> issueRecoveryCodes(long userId) {
        List<String> plainCodes = TotpUtil.generateRecoveryCodes(RECOVERY_CODE_COUNT);
        List<String> hashes = plainCodes.stream()
                .map(TotpUtil::hashRecoveryCode)
                .collect(Collectors.toList());
        mfaRepository.replaceRecoveryCodes(userId, hashes);
        return plainCodes;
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
