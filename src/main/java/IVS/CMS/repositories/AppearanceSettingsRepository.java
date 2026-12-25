package IVS.CMS.repositories;

import java.util.Optional;

public interface AppearanceSettingsRepository {
    Optional<String> findByKey(String settingKey);

    void upsert(String settingKey, Long userId, String settingsJson, Long updatedBy);
}
