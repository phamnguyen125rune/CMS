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

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public void setMaxAttempts(int maxAttempts) {
        this.maxAttempts = maxAttempts;
    }
}
