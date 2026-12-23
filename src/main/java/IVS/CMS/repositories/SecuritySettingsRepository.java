package IVS.CMS.repositories;

import java.util.List;
import java.util.Map;

public interface SecuritySettingsRepository {

    Map<String, String> findAllSettings();

    void upsertSetting(String key, String jsonValue, String description, Long userId);

    List<String> findActiveRoleNames();

    boolean existsActiveRoleByName(String roleName);
}
