package IVS.CMS.services;

import IVS.CMS.services.dto.security.PublicSecurityPolicyDTO;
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

    long resolveLockMinutes(int lockCount);
}
