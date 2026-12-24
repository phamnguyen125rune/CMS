package IVS.CMS.services.impl;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import IVS.CMS.audit.events.AuditLogEvent;
import IVS.CMS.config.LoginSecurityConfig;
import IVS.CMS.config.OtpConfig;
import IVS.CMS.config.PasswordPolicyConfig;
import IVS.CMS.domain.RoleSecurityPolicy;
import IVS.CMS.repositories.SecuritySettingsRepository;
import IVS.CMS.security.SecretEncryptionService;
import IVS.CMS.security.SecurityService;
import IVS.CMS.services.SecuritySettingsService;
import IVS.CMS.services.dto.security.PublicSecurityPolicyDTO;
import IVS.CMS.services.dto.security.RoleSecurityPolicyDTO;
import IVS.CMS.services.dto.security.RoleSecurityPolicyUpdateDTO;
import IVS.CMS.services.dto.security.SecuritySettingsDTO;
import IVS.CMS.services.dto.security.SecuritySettingsDTO.CaptchaSettings;
import IVS.CMS.services.dto.security.SecuritySettingsDTO.EnvStatus;
import IVS.CMS.services.dto.security.SecuritySettingsDTO.LockoutSettings;
import IVS.CMS.services.dto.security.SecuritySettingsDTO.MfaSettings;
import IVS.CMS.services.dto.security.SecuritySettingsDTO.OAuthSettings;
import IVS.CMS.services.dto.security.SecuritySettingsDTO.OtpSettings;
import IVS.CMS.services.dto.security.SecuritySettingsDTO.PasswordSettings;
import IVS.CMS.services.dto.security.SecuritySettingsDTO.SessionSettings;
import IVS.CMS.services.error.BadRequestException;

@Service
public class SecuritySettingsServiceImpl implements SecuritySettingsService {

    private static final Logger log = LoggerFactory.getLogger(SecuritySettingsServiceImpl.class);

    private static final String KEY_PASSWORD = "password";
    private static final String KEY_LOCKOUT = "lockout";
    private static final String KEY_SESSION = "session";
    private static final String KEY_OAUTH = "oauth";
    private static final String KEY_OTP = "otp";
    private static final String KEY_CAPTCHA = "captcha";
    private static final String KEY_MFA = "mfa";

    private static final Set<String> VALID_CAPTCHA_LOGIN_MODES = Set.of("OFF", "AFTER_FAILS", "ALWAYS");
    private static final Set<String> VALID_MFA_MODES = Set.of("OFF", "OPTIONAL", "REQUIRED");

    private final SecuritySettingsRepository securitySettingsRepository;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final LoginSecurityConfig loginSecurityConfig;
    private final PasswordPolicyConfig passwordPolicyConfig;
    private final OtpConfig otpConfig;
    private final SecretEncryptionService secretEncryptionService;

    @Value("${CMS.jwt.base64-secret:}")
    private String jwtSecret;

    @Value("${CMS.jwt.access-token-validity-in-seconds:86400}")
    private long accessTokenValiditySeconds;

    @Value("${CMS.jwt.refresh-token-validity-in-seconds:604800}")
    private long refreshTokenValiditySeconds;

    @Value("${CMS.auth.refresh-cookie-secure:false}")
    private boolean refreshCookieSecure;

    @Value("${cms.openapi.enabled:true}")
    private boolean openApiEnabled;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    @Value("${google.client.id:}")
    private String googleClientId;

    @Value("${google.client.secret:}")
    private String googleClientSecret;

    @Value("${CMS.oauth2.default-role:Customer}")
    private String oauthDefaultRole;

    @Value("${cloudinary.cloud-name:}")
    private String cloudinaryCloudName;

    @Value("${cloudinary.api-key:}")
    private String cloudinaryApiKey;

    @Value("${cloudinary.api-secret:}")
    private String cloudinaryApiSecret;

    @Value("${CLOUDFLARE_TURNSTILE_SECRET_KEY:}")
    private String turnstileSecretKey;

    private volatile SecuritySettingsDTO cachedSettings;

    public SecuritySettingsServiceImpl(
            SecuritySettingsRepository securitySettingsRepository,
            ObjectMapper objectMapper,
            ApplicationEventPublisher eventPublisher,
            LoginSecurityConfig loginSecurityConfig,
            PasswordPolicyConfig passwordPolicyConfig,
            OtpConfig otpConfig,
            SecretEncryptionService secretEncryptionService) {
        this.securitySettingsRepository = securitySettingsRepository;
        this.objectMapper = objectMapper;
        this.eventPublisher = eventPublisher;
        this.loginSecurityConfig = loginSecurityConfig;
        this.passwordPolicyConfig = passwordPolicyConfig;
        this.otpConfig = otpConfig;
        this.secretEncryptionService = secretEncryptionService;
    }

    @Override
    public SecuritySettingsDTO getSettings() {
        SecuritySettingsDTO snapshot = cachedSettings;
        if (snapshot != null) {
            return snapshot;
        }
        synchronized (this) {
            if (cachedSettings == null) {
                cachedSettings = loadSettings();
            }
            return cachedSettings;
        }
    }

    @Override
    @Transactional
    public SecuritySettingsDTO updateSettings(SecuritySettingsDTO request) {
        if (request == null) {
            throw new BadRequestException("Dữ liệu cấu hình bảo mật không được để trống");
        }

        SecuritySettingsDTO current = getSettings();
        SecuritySettingsDTO normalized = mergeAndValidate(current, request);

        Long currentUserId = SecurityService.getCurrentUserId().orElse(null);
        upsertSetting(KEY_PASSWORD, normalized.getPassword(), "Chính sách độ mạnh mật khẩu", currentUserId);
        upsertSetting(KEY_LOCKOUT, normalized.getLockout(), "Chính sách chống brute-force và khóa tạm thời tài khoản", currentUserId);
        upsertSetting(KEY_SESSION, normalized.getSession(), "Cấu hình thời hạn Access/Refresh Token", currentUserId);
        upsertSetting(KEY_OAUTH, normalized.getOauth(), "Cấu hình đăng nhập Google OAuth2", currentUserId);
        upsertSetting(KEY_OTP, normalized.getOtp(), "Cấu hình mã OTP gửi qua email", currentUserId);
        upsertSetting(KEY_CAPTCHA, normalized.getCaptcha(), "Cấu hình Cloudflare Turnstile (CAPTCHA tùy chọn)", currentUserId);
        upsertSetting(KEY_MFA, normalized.getMfa(), "Cấu hình xác thực 2 lớp (2FA / TOTP)", currentUserId);

        cachedSettings = null;
        SecuritySettingsDTO updated = getSettings();

        eventPublisher.publishEvent(new AuditLogEvent(
                currentUserId,
                "SECURITY_SETTINGS",
                0L,
                "UPDATE",
                current,
                updated,
                200));

        return updated;
    }

    @Override
    public PublicSecurityPolicyDTO getPublicPolicy() {
        SecuritySettingsDTO settings = getSettings();
        CaptchaSettings captcha = settings.getCaptcha();
        return PublicSecurityPolicyDTO.builder()
                .googleOAuthEnabled(settings.getOauth().isGoogleEnabled())
                .passwordPolicy(settings.getPassword())
                .captchaEnabled(captcha.isEnabled() && !isBlank(captcha.getSiteKey()) && !isBlank(turnstileSecretKey))
                .captchaSiteKey(captcha.getSiteKey())
                .captchaLoginMode(captcha.getLoginMode())
                .captchaLoginFailThreshold(captcha.getLoginFailThreshold())
                .captchaForgotPassword(captcha.isForgotPassword())
                .captchaContactForm(captcha.isContactForm())
                .build();
    }

    @Override
    public PasswordSettings getPasswordSettings() {
        return getSettings().getPassword();
    }

    @Override
    public LockoutSettings getLockoutSettings() {
        return getSettings().getLockout();
    }

    @Override
    public SessionSettings getSessionSettings() {
        return getSettings().getSession();
    }

    @Override
    public OAuthSettings getOAuthSettings() {
        return getSettings().getOauth();
    }

    @Override
    public OtpSettings getOtpSettings() {
        return getSettings().getOtp();
    }

    @Override
    public CaptchaSettings getCaptchaSettings() {
        return getSettings().getCaptcha();
    }

    @Override
    public MfaSettings getMfaSettings() {
        return getSettings().getMfa();
    }

    @Override
    public List<RoleSecurityPolicyDTO> getRolePolicies() {
        List<RoleSecurityPolicyDTO> policies = securitySettingsRepository.findRolePolicies();
        for (RoleSecurityPolicyDTO dto : policies) {
            dto.setProtected(loginSecurityConfig.isProtectedRoleName(dto.getRoleName()));
        }
        return policies;
    }

    @Override
    @Transactional
    public RoleSecurityPolicyDTO updateRolePolicy(long roleId, RoleSecurityPolicyUpdateDTO request) {
        if (request == null) {
            throw new BadRequestException("Dữ liệu chính sách vai trò không được để trống");
        }
        String roleName = securitySettingsRepository.findActiveRoleNameById(roleId)
                .orElseThrow(() -> new BadRequestException("Vai trò không tồn tại hoặc đã bị khóa"));

        String mfaMode = request.getMfaMode() != null
                ? request.getMfaMode().trim().toUpperCase(Locale.ROOT)
                : "OFF";
        if (!VALID_MFA_MODES.contains(mfaMode)) {
            throw new BadRequestException("Chế độ 2FA không hợp lệ. Chỉ nhận OFF, OPTIONAL hoặc REQUIRED");
        }
        int maxSessions = request.getMaxSessions();
        if (maxSessions < 0 || maxSessions > 20) {
            throw new BadRequestException("Giới hạn phiên đăng nhập phải trong khoảng 0 (không giới hạn) - 20");
        }

        if ("REQUIRED".equals(mfaMode)) {
            if (!secretEncryptionService.isConfigured()) {
                throw new BadRequestException("Chưa cấu hình TOTP_ENCRYPTION_KEY trong .env nên chưa thể bắt buộc 2FA.");
            }
            if (loginSecurityConfig.isProtectedRoleName(roleName)) {
                long verifiedCount = securitySettingsRepository.countVerifiedMfaUsersByRoleId(roleId);
                if (verifiedCount <= 0) {
                    throw new BadRequestException(
                            "Chống tự khóa Admin: Cần ít nhất 1 tài khoản thuộc vai trò '" + roleName
                                    + "' đã bật 2FA trước khi đặt chế độ Bắt buộc.");
                }
            }
        }

        RoleSecurityPolicy previous = securitySettingsRepository.findRolePolicyByRoleId(roleId).orElse(null);
        Long actorId = SecurityService.getCurrentUserId().orElse(null);
        securitySettingsRepository.upsertRolePolicy(roleId, mfaMode, maxSessions, actorId);

        RoleSecurityPolicyDTO updated = getRolePolicies().stream()
                .filter(p -> p.getRoleId() == roleId)
                .findFirst()
                .orElse(RoleSecurityPolicyDTO.builder()
                        .roleId(roleId)
                        .roleName(roleName)
                        .isProtected(loginSecurityConfig.isProtectedRoleName(roleName))
                        .mfaMode(mfaMode)
                        .maxSessions(maxSessions)
                        .build());

        eventPublisher.publishEvent(new AuditLogEvent(
                actorId,
                "ROLE_SECURITY_POLICY",
                roleId,
                "UPDATE",
                previous,
                updated,
                200));

        return updated;
    }

    @Override
    public long resolveLockMinutes(int lockCount) {
        List<Long> durations = getLockoutSettings().getDurationsMinutes();
        if (durations == null || durations.isEmpty()) {
            return loginSecurityConfig.resolveLockMinutes(lockCount);
        }
        int index = Math.max(0, Math.min(lockCount - 1, durations.size() - 1));
        return durations.get(index);
    }

    private SecuritySettingsDTO loadSettings() {
        SecuritySettingsDTO defaults = buildDefaults();
        Map<String, String> rows = securitySettingsRepository.findAllSettings();
        for (Map.Entry<String, String> entry : rows.entrySet()) {
            applySetting(defaults, entry.getKey(), entry.getValue());
        }
        defaults.setAvailableOAuthRoles(loadSelectableOAuthRoles());
        defaults.setEnvStatus(buildEnvStatus());
        return defaults;
    }

    private List<String> loadSelectableOAuthRoles() {
        List<String> roleNames = securitySettingsRepository.findActiveRoleNames();
        return roleNames.stream()
                .filter(name -> name != null && !name.isBlank())
                .filter(name -> !loginSecurityConfig.isProtectedRoleName(name))
                .filter(name -> !"DEFAULT_ROLE".equalsIgnoreCase(name.trim()))
                .collect(Collectors.toList());
    }

    private void applySetting(SecuritySettingsDTO target, String key, String json) {
        try {
            switch (key) {
                case KEY_PASSWORD -> target.setPassword(objectMapper.readValue(json, PasswordSettings.class));
                case KEY_LOCKOUT -> target.setLockout(objectMapper.readValue(json, LockoutSettings.class));
                case KEY_SESSION -> target.setSession(objectMapper.readValue(json, SessionSettings.class));
                case KEY_OAUTH -> target.setOauth(objectMapper.readValue(json, OAuthSettings.class));
                case KEY_OTP -> target.setOtp(objectMapper.readValue(json, OtpSettings.class));
                case KEY_CAPTCHA -> target.setCaptcha(objectMapper.readValue(json, CaptchaSettings.class));
                case KEY_MFA -> target.setMfa(objectMapper.readValue(json, MfaSettings.class));
                default -> {
                    // Ignore unknown keys for forward compatibility.
                }
            }
        } catch (JsonProcessingException ex) {
            log.warn("Invalid JSON in security_settings for key '{}', keeping default: {}", key, ex.getMessage());
        }
    }

    private void upsertSetting(String key, Object value, String description, Long userId) {
        String json;
        try {
            json = objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new BadRequestException("Không thể tuần tự hóa cấu hình '" + key + "'");
        }

        securitySettingsRepository.upsertSetting(key, json, description, userId);
    }

    private SecuritySettingsDTO mergeAndValidate(SecuritySettingsDTO current, SecuritySettingsDTO req) {
        return SecuritySettingsDTO.builder()
                .password(validatePassword(req.getPassword() != null ? req.getPassword() : current.getPassword()))
                .lockout(validateLockout(req.getLockout() != null ? req.getLockout() : current.getLockout()))
                .session(validateSession(req.getSession() != null ? req.getSession() : current.getSession()))
                .oauth(validateOAuth(req.getOauth() != null ? req.getOauth() : current.getOauth()))
                .otp(validateOtp(req.getOtp() != null ? req.getOtp() : current.getOtp()))
                .captcha(validateCaptcha(req.getCaptcha() != null ? req.getCaptcha() : current.getCaptcha()))
                .mfa(validateMfa(req.getMfa() != null ? req.getMfa() : current.getMfa()))
                .availableOAuthRoles(current.getAvailableOAuthRoles())
                .envStatus(current.getEnvStatus())
                .build();
    }

    private PasswordSettings validatePassword(PasswordSettings p) {
        if (p.getMinLength() < 6 || p.getMinLength() > 64) {
            throw new BadRequestException("Độ dài mật khẩu tối thiểu phải trong khoảng 6 - 64");
        }
        if (p.getMaxLength() < p.getMinLength() || p.getMaxLength() > 256) {
            throw new BadRequestException("Độ dài mật khẩu tối đa phải >= tối thiểu và <= 256");
        }
        if (p.getMinDigits() < 0 || p.getMinDigits() > p.getMinLength()) {
            throw new BadRequestException("Số chữ số tối thiểu phải từ 0 đến độ dài tối thiểu");
        }
        return PasswordSettings.builder()
                .minLength(p.getMinLength())
                .maxLength(p.getMaxLength())
                .requireUppercase(p.isRequireUppercase())
                .requireLowercase(p.isRequireLowercase())
                .requireDigit(p.isRequireDigit() || p.getMinDigits() > 0)
                .minDigits(p.getMinDigits())
                .requireSpecialChar(p.isRequireSpecialChar())
                .build();
    }

    private LockoutSettings validateLockout(LockoutSettings l) {
        if (l.getMaxAttempts() < 3 || l.getMaxAttempts() > 20) {
            throw new BadRequestException("Số lần đăng nhập sai tối đa phải trong khoảng 3 - 20");
        }
        List<Long> durations = l.getDurationsMinutes() == null
                ? List.of(1L, 5L, 15L, 30L, 60L)
                : l.getDurationsMinutes().stream()
                        .filter(d -> d != null)
                        .collect(Collectors.toList());
        if (durations.isEmpty()) {
            throw new BadRequestException("Cần ít nhất 1 mức thời gian khóa (phút)");
        }
        for (Long duration : durations) {
            if (duration < 1 || duration > 1440) {
                throw new BadRequestException("Mỗi mức thời gian khóa phải trong khoảng 1 - 1440 phút");
            }
        }
        return LockoutSettings.builder()
                .enabled(l.isEnabled())
                .maxAttempts(l.getMaxAttempts())
                .durationsMinutes(durations)
                .build();
    }

    private SessionSettings validateSession(SessionSettings s) {
        if (s.getAccessTokenMinutes() < 5 || s.getAccessTokenMinutes() > 1440) {
            throw new BadRequestException("Thời hạn Access Token phải trong khoảng 5 - 1440 phút");
        }
        if (s.getRefreshTokenDays() < 1 || s.getRefreshTokenDays() > 30) {
            throw new BadRequestException("Thời hạn Refresh Token phải trong khoảng 1 - 30 ngày");
        }
        if (s.getRefreshGraceSeconds() < 0 || s.getRefreshGraceSeconds() > 60) {
            throw new BadRequestException("Khoảng đệm đồng bộ đa tab phải trong khoảng 0 - 60 giây");
        }
        return SessionSettings.builder()
                .accessTokenMinutes(s.getAccessTokenMinutes())
                .refreshTokenDays(s.getRefreshTokenDays())
                .multiDeviceEnabled(s.isMultiDeviceEnabled())
                .refreshRotationEnabled(s.isRefreshRotationEnabled())
                .reuseDetectionEnabled(s.isReuseDetectionEnabled())
                .refreshGraceSeconds(s.getRefreshGraceSeconds())
                .build();
    }

    private OAuthSettings validateOAuth(OAuthSettings o) {
        String defaultRole = o.getDefaultRoleName() != null ? o.getDefaultRoleName().trim() : "";
        if (defaultRole.isEmpty()) {
            throw new BadRequestException("Vai trò mặc định cho Google OAuth không được để trống");
        }
        if (loginSecurityConfig.isProtectedRoleName(defaultRole)) {
            throw new BadRequestException("Không được gán vai trò quản trị đặc quyền làm mặc định cho Google OAuth");
        }
        if (!securitySettingsRepository.existsActiveRoleByName(defaultRole)) {
            throw new BadRequestException("Vai trò mặc định không tồn tại hoặc đã bị khóa: " + defaultRole);
        }
        List<String> domains = o.getAllowedDomains() == null
                ? List.of()
                : o.getAllowedDomains().stream()
                        .filter(d -> d != null && !d.trim().isEmpty())
                        .map(d -> d.trim().toLowerCase(Locale.ROOT).replaceFirst("^@", ""))
                        .distinct()
                        .collect(Collectors.toList());
        return OAuthSettings.builder()
                .googleEnabled(o.isGoogleEnabled())
                .autoProvisionUser(o.isAutoProvisionUser())
                .defaultRoleName(defaultRole)
                .allowedDomains(domains)
                .build();
    }

    private OtpSettings validateOtp(OtpSettings o) {
        if (o.getValidityMinutes() < 2 || o.getValidityMinutes() > 15) {
            throw new BadRequestException("Thời hạn mã OTP phải trong khoảng 2 - 15 phút");
        }
        if (o.getResendDelaySeconds() < 30 || o.getResendDelaySeconds() > 300) {
            throw new BadRequestException("Thời gian chờ gửi lại OTP phải trong khoảng 30 - 300 giây");
        }
        if (o.getMaxAttempts() < 3 || o.getMaxAttempts() > 10) {
            throw new BadRequestException("Số lần nhập sai OTP tối đa phải trong khoảng 3 - 10");
        }
        if (o.getResetTokenValidityMinutes() < 5 || o.getResetTokenValidityMinutes() > 30) {
            throw new BadRequestException("Thời hạn mã đặt lại mật khẩu phải trong khoảng 5 - 30 phút");
        }
        return OtpSettings.builder()
                .validityMinutes(o.getValidityMinutes())
                .resendDelaySeconds(o.getResendDelaySeconds())
                .maxAttempts(o.getMaxAttempts())
                .resetTokenValidityMinutes(o.getResetTokenValidityMinutes())
                .build();
    }

    private CaptchaSettings validateCaptcha(CaptchaSettings c) {
        String loginMode = c.getLoginMode() != null ? c.getLoginMode().trim().toUpperCase(Locale.ROOT) : "";
        if (!VALID_CAPTCHA_LOGIN_MODES.contains(loginMode)) {
            throw new BadRequestException("Chế độ CAPTCHA đăng nhập không hợp lệ. Chỉ nhận OFF, AFTER_FAILS hoặc ALWAYS");
        }
        if (c.getLoginFailThreshold() < 1 || c.getLoginFailThreshold() > 10) {
            throw new BadRequestException("Ngưỡng số lần sai để bật CAPTCHA phải trong khoảng 1 - 10");
        }
        String siteKey = c.getSiteKey() != null ? c.getSiteKey().trim() : "";
        if (c.isEnabled()) {
            if (isBlank(turnstileSecretKey)) {
                throw new BadRequestException(
                        "Chưa cấu hình CLOUDFLARE_TURNSTILE_SECRET_KEY trong .env nên chưa thể bật Turnstile.");
            }
            if (siteKey.isEmpty()) {
                throw new BadRequestException("Vui lòng nhập Site Key của Cloudflare Turnstile khi bật CAPTCHA.");
            }
        }
        return CaptchaSettings.builder()
                .enabled(c.isEnabled())
                .siteKey(siteKey)
                .loginMode(loginMode)
                .loginFailThreshold(c.getLoginFailThreshold())
                .forgotPassword(c.isForgotPassword())
                .contactForm(c.isContactForm())
                .build();
    }

    private MfaSettings validateMfa(MfaSettings m) {
        if (m.getGracePeriodDays() < 0 || m.getGracePeriodDays() > 30) {
            throw new BadRequestException("Thời gian ân hạn 2FA phải trong khoảng 0 - 30 ngày");
        }
        if (m.getMaxChallengeAttempts() < 3 || m.getMaxChallengeAttempts() > 10) {
            throw new BadRequestException("Số lần nhập sai mã 2FA tối đa phải trong khoảng 3 - 10");
        }
        if (m.isEnabled() && !secretEncryptionService.isConfigured()) {
            throw new BadRequestException(
                    "Chưa cấu hình TOTP_ENCRYPTION_KEY trong .env nên chưa thể bật xác thực 2 lớp (2FA).");
        }
        return MfaSettings.builder()
                .enabled(m.isEnabled())
                .gracePeriodDays(m.getGracePeriodDays())
                .recoveryCodesEnabled(m.isRecoveryCodesEnabled())
                .maxChallengeAttempts(m.getMaxChallengeAttempts())
                .build();
    }

    private SecuritySettingsDTO buildDefaults() {
        int accessMinutes = (int) Math.max(5, Math.min(1440, accessTokenValiditySeconds / 60));
        int refreshDays = (int) Math.max(1, Math.min(30, refreshTokenValiditySeconds / 86400));

        return SecuritySettingsDTO.builder()
                .password(PasswordSettings.builder()
                        .minLength(passwordPolicyConfig.getMinLength())
                        .maxLength(passwordPolicyConfig.getMaxLength())
                        .requireUppercase(passwordPolicyConfig.isRequireUppercase())
                        .requireLowercase(passwordPolicyConfig.isRequireLowercase())
                        .requireDigit(passwordPolicyConfig.isRequireDigit())
                        .minDigits(passwordPolicyConfig.getMinDigits())
                        .requireSpecialChar(passwordPolicyConfig.isRequireSpecialChar())
                        .build())
                .lockout(LockoutSettings.builder()
                        .enabled(true)
                        .maxAttempts(loginSecurityConfig.getMaxLoginAttempts())
                        .durationsMinutes(loginSecurityConfig.getLockMinutes())
                        .build())
                .session(SessionSettings.builder()
                        .accessTokenMinutes(accessMinutes)
                        .refreshTokenDays(refreshDays)
                        .multiDeviceEnabled(true)
                        .refreshRotationEnabled(true)
                        .reuseDetectionEnabled(true)
                        .refreshGraceSeconds(10)
                        .build())
                .oauth(OAuthSettings.builder()
                        .googleEnabled(true)
                        .autoProvisionUser(true)
                        .defaultRoleName(oauthDefaultRole)
                        .allowedDomains(List.of())
                        .build())
                .otp(OtpSettings.builder()
                        .validityMinutes((int) otpConfig.getValidityInMinutes())
                        .resendDelaySeconds((int) otpConfig.getResendDelayInSeconds())
                        .maxAttempts(otpConfig.getMaxAttempts())
                        .resetTokenValidityMinutes((int) otpConfig.getResetTokenValidityInMinutes())
                        .build())
                .captcha(CaptchaSettings.builder()
                        .enabled(false)
                        .siteKey("")
                        .loginMode("AFTER_FAILS")
                        .loginFailThreshold(3)
                        .forgotPassword(true)
                        .contactForm(true)
                        .build())
                .mfa(MfaSettings.builder()
                        .enabled(false)
                        .gracePeriodDays(7)
                        .recoveryCodesEnabled(true)
                        .maxChallengeAttempts(5)
                        .build())
                .build();
    }

    private EnvStatus buildEnvStatus() {
        return EnvStatus.builder()
                .jwtSecretConfigured(!isBlank(jwtSecret))
                .refreshCookieSecure(refreshCookieSecure)
                .openApiEnabled(openApiEnabled)
                .mailConfigured(!isBlank(mailUsername) && !isBlank(mailPassword))
                .googleOAuthConfigured(!isBlank(googleClientId) && !isBlank(googleClientSecret))
                .cloudinaryConfigured(!isBlank(cloudinaryCloudName) && !isBlank(cloudinaryApiKey) && !isBlank(cloudinaryApiSecret))
                .turnstileSecretConfigured(!isBlank(turnstileSecretKey))
                .totpEncryptionKeyConfigured(secretEncryptionService.isConfigured())
                .build();
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
