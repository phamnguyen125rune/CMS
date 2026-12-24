package IVS.CMS.services.dto.security;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SecuritySettingsDTO {

    private PasswordSettings password;
    private LockoutSettings lockout;
    private SessionSettings session;
    private OAuthSettings oauth;
    private OtpSettings otp;
    private CaptchaSettings captcha;
    private MfaSettings mfa;
    private List<String> availableOAuthRoles;
    private EnvStatus envStatus;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PasswordSettings {
        private int minLength;
        private int maxLength;
        private boolean requireUppercase;
        private boolean requireLowercase;
        private boolean requireDigit;
        private int minDigits;
        private boolean requireSpecialChar;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LockoutSettings {
        private boolean enabled;
        private int maxAttempts;
        private List<Long> durationsMinutes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SessionSettings {
        private int accessTokenMinutes;
        private int refreshTokenDays;
        @Builder.Default
        private boolean multiDeviceEnabled = true;
        @Builder.Default
        private boolean refreshRotationEnabled = true;
        @Builder.Default
        private boolean reuseDetectionEnabled = true;
        @Builder.Default
        private int refreshGraceSeconds = 10;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OAuthSettings {
        private boolean googleEnabled;
        private boolean autoProvisionUser;
        private String defaultRoleName;
        private List<String> allowedDomains;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OtpSettings {
        private int validityMinutes;
        private int resendDelaySeconds;
        private int maxAttempts;
        private int resetTokenValidityMinutes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CaptchaSettings {
        private boolean enabled;
        private String siteKey;
        private String loginMode;
        private int loginFailThreshold;
        private boolean forgotPassword;
        private boolean contactForm;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MfaSettings {
        private boolean enabled;
        @Builder.Default
        private int gracePeriodDays = 7;
        @Builder.Default
        private boolean recoveryCodesEnabled = true;
        @Builder.Default
        private int maxChallengeAttempts = 5;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EnvStatus {
        private boolean jwtSecretConfigured;
        private boolean refreshCookieSecure;
        private boolean openApiEnabled;
        private boolean mailConfigured;
        private boolean googleOAuthConfigured;
        private boolean cloudinaryConfigured;
        private boolean turnstileSecretConfigured;
        private boolean totpEncryptionKeyConfigured;
    }
}
