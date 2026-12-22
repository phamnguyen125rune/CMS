package IVS.CMS.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Cấu hình xác thực OTP (application.properties: cms.otp.*).
 * Áp dụng tại AuthOtpServiceImpl.
 */
@Configuration
@ConfigurationProperties(prefix = "cms.otp")
public class OtpConfig {

    private int maxAttempts = 5;
    private long validityInMinutes = 5;
    private long resendDelayInSeconds = 60;
    private long resetTokenValidityInMinutes = 10;
    private String mailFrom = "";

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public void setMaxAttempts(int maxAttempts) {
        this.maxAttempts = maxAttempts;
    }

    public long getValidityInMinutes() {
        return validityInMinutes;
    }

    public void setValidityInMinutes(long validityInMinutes) {
        this.validityInMinutes = validityInMinutes;
    }

    public long getResendDelayInSeconds() {
        return resendDelayInSeconds;
    }

    public void setResendDelayInSeconds(long resendDelayInSeconds) {
        this.resendDelayInSeconds = resendDelayInSeconds;
    }

    public long getResetTokenValidityInMinutes() {
        return resetTokenValidityInMinutes;
    }

    public void setResetTokenValidityInMinutes(long resetTokenValidityInMinutes) {
        this.resetTokenValidityInMinutes = resetTokenValidityInMinutes;
    }

    public String getMailFrom() {
        return mailFrom;
    }

    public void setMailFrom(String mailFrom) {
        this.mailFrom = mailFrom;
    }
}
