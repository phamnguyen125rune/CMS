package IVS.CMS.services.dto.security;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RoleSecurityPolicyUpdateDTO {
    private String mfaMode;
    private int maxSessions;
}
