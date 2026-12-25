package IVS.CMS.services;

import java.util.List;

import IVS.CMS.services.dto.security.PublicSecurityPolicyDTO;
import IVS.CMS.services.dto.security.RoleSecurityPolicyDTO;
import IVS.CMS.services.dto.security.RoleSecurityPolicyUpdateDTO;
import IVS.CMS.services.dto.security.SecuritySettingsDTO;

public interface SecuritySettingsService {

    SecuritySettingsDTO getSettings();

    SecuritySettingsDTO updateSettings(SecuritySettingsDTO request);

    PublicSecurityPolicyDTO getPublicPolicy();

    SecuritySettingsDTO.PasswordSettings getPasswordSettings();

    SecuritySettingsDTO.LockoutSettings getLockoutSettings();

    SecuritySettingsDTO.SessionSettings getSessionSettings();

    SecuritySettingsDTO.OAuthSettings getOAuthSettings();

    SecuritySettingsDTO.OtpSettings getOtpSettings();

    SecuritySettingsDTO.CaptchaSettings getCaptchaSettings();

    SecuritySettingsDTO.MfaSettings getMfaSettings();

    List<RoleSecurityPolicyDTO> getRolePolicies();

    RoleSecurityPolicyDTO updateRolePolicy(long roleId, RoleSecurityPolicyUpdateDTO request);

    long resolveLockMinutes(int lockCount);
}
