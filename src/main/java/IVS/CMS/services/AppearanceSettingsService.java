package IVS.CMS.services;

import IVS.CMS.services.dto.request.AppearanceConfig;

public interface AppearanceSettingsService {
    AppearanceConfig getClientAppearance();

    AppearanceConfig updateClientAppearance(AppearanceConfig config, Long userId);

    AppearanceConfig getAdminAppearance(Long userId);

    AppearanceConfig updateAdminAppearance(AppearanceConfig config, Long userId);
}
