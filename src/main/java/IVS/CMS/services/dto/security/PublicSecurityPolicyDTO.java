package IVS.CMS.services.dto.security;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublicSecurityPolicyDTO {
    private boolean googleOAuthEnabled;
    private SecuritySettingsDTO.PasswordSettings passwordPolicy;
}
