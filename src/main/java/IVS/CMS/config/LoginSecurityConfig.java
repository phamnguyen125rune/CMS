package IVS.CMS.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Cấu hình khóa đăng nhập, mật khẩu reset và OAuth ticket (application.properties: cms.security.*).
 * Áp dụng tại AuthServiceImpl, UserServiceImpl và OAuthLoginTicketServiceImpl.
 */
@Configuration
@ConfigurationProperties(prefix = "cms.security")
public class LoginSecurityConfig {

    private int maxLoginAttempts = 5;
    private List<Long> lockMinutes = List.of(1L, 5L, 15L, 30L, 60L);
    private String defaultResetPassword = "123456";
    private int oauthTicketBytes = 32;
    private long oauthTicketValiditySeconds = 120;
    private List<String> protectedRoleNames = List.of("Admin", "SUPER_ADMIN");

    public int getMaxLoginAttempts() {
        return maxLoginAttempts;
    }

    public void setMaxLoginAttempts(int maxLoginAttempts) {
        this.maxLoginAttempts = maxLoginAttempts;
    }

    public List<Long> getLockMinutes() {
        return lockMinutes;
    }

    public void setLockMinutes(List<Long> lockMinutes) {
        this.lockMinutes = lockMinutes;
    }

    public String getDefaultResetPassword() {
        return defaultResetPassword;
    }

    public void setDefaultResetPassword(String defaultResetPassword) {
        this.defaultResetPassword = defaultResetPassword;
    }

    public int getOauthTicketBytes() {
        return oauthTicketBytes;
    }

    public void setOauthTicketBytes(int oauthTicketBytes) {
        this.oauthTicketBytes = oauthTicketBytes;
    }

    public long getOauthTicketValiditySeconds() {
        return oauthTicketValiditySeconds;
    }

    public void setOauthTicketValiditySeconds(long oauthTicketValiditySeconds) {
        this.oauthTicketValiditySeconds = oauthTicketValiditySeconds;
    }

    public List<String> getProtectedRoleNames() {
        return protectedRoleNames;
    }

    public void setProtectedRoleNames(List<String> protectedRoleNames) {
        this.protectedRoleNames = protectedRoleNames;
    }

    public boolean isProtectedRoleName(String roleName) {
        if (roleName == null || roleName.isBlank() || protectedRoleNames == null) {
            return false;
        }
        String normalized = roleName.trim();
        return protectedRoleNames.stream()
                .filter(name -> name != null && !name.isBlank())
                .anyMatch(name -> name.trim().equalsIgnoreCase(normalized));
    }

    public long resolveLockMinutes(int lockCount) {
        if (lockMinutes == null || lockMinutes.isEmpty()) {
            return 1L;
        }
        int index = Math.max(0, Math.min(lockCount - 1, lockMinutes.size() - 1));
        return lockMinutes.get(index);
    }
}
