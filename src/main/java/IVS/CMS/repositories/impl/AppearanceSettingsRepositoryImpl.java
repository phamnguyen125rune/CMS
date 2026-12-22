package IVS.CMS.repositories.impl;

import java.util.Optional;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import IVS.CMS.repositories.AppearanceSettingsRepository;
import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class AppearanceSettingsRepositoryImpl implements AppearanceSettingsRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Override
    public Optional<String> findByKey(String settingKey) {
        String sql = """
                SELECT settings_json
                FROM appearance_settings
                WHERE setting_key = :settingKey
                """;

        return jdbcTemplate.query(sql, new MapSqlParameterSource("settingKey", settingKey),
                (rs, rowNum) -> rs.getString("settings_json")).stream().findFirst();
    }

    @Override
    public void upsert(String settingKey, Long userId, String settingsJson, Long updatedBy) {
        String sql = """
                INSERT INTO appearance_settings (setting_key, user_id, settings_json, updated_at, updated_by)
                VALUES (:settingKey, :userId, CAST(:settingsJson AS JSON), CURRENT_TIMESTAMP(6), :updatedBy)
                ON DUPLICATE KEY UPDATE
                    settings_json = VALUES(settings_json),
                    updated_at = CURRENT_TIMESTAMP(6),
                    updated_by = VALUES(updated_by)
                """;

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("settingKey", settingKey)
                .addValue("userId", userId)
                .addValue("settingsJson", settingsJson)
                .addValue("updatedBy", updatedBy);

        jdbcTemplate.update(sql, params);
    }
}
