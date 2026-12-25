package IVS.CMS.services.dto.security;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoleSecurityPolicyDTO {
    private long roleId;
    private String roleName;
    private boolean isSystem;
    private boolean isProtected;
    private String mfaMode;
    private int maxSessions;
    private long totalUsers;
    private long mfaEnabledUsers;
    private LocalDateTime updatedAt;
}
