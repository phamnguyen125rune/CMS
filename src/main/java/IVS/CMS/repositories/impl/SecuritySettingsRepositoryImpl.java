package IVS.CMS.repositories.impl;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import IVS.CMS.repositories.SecuritySettingsRepository;

@Repository
public class SecuritySettingsRepositoryImpl implements SecuritySettingsRepository {

    private final JdbcTemplate jdbcTemplate;

    public SecuritySettingsRepositoryImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Map<String, String> findAllSettings() {
        String sql = "SELECT setting_key, setting_value_json FROM security_settings";
        Map<String, String> results = new LinkedHashMap<>();
        jdbcTemplate.query(sql, rs -> {
            String key = rs.getString("setting_key");
            String value = rs.getString("setting_value_json");
            if (key != null && value != null) {
                results.put(key, value);
            }
        });
        return results;
    }

    @Override
    public void upsertSetting(String key, String jsonValue, String description, Long userId) {
        String sql = """
                INSERT INTO security_settings (setting_key, setting_value_json, description, created_by, updated_by)
                VALUES (?, CAST(? AS JSON), ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    setting_value_json = VALUES(setting_value_json),
                    description = VALUES(description),
                    updated_by = VALUES(updated_by)
                """;
        jdbcTemplate.update(sql, key, jsonValue, description, userId, userId);
    }

    @Override
    public List<String> findActiveRoleNames() {
        return jdbcTemplate.queryForList(
                "SELECT role_name FROM roles WHERE is_active = TRUE ORDER BY role_id ASC",
                String.class);
    }

    @Override
    public boolean existsActiveRoleByName(String roleName) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM roles WHERE role_name = ? AND is_active = TRUE",
                Integer.class,
                roleName);
        return count != null && count > 0;
    }
}
