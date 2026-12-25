package IVS.CMS.repositories.impl;

import java.sql.Timestamp;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import IVS.CMS.domain.RoleSecurityPolicy;
import IVS.CMS.repositories.SecuritySettingsRepository;
import IVS.CMS.services.dto.security.RoleSecurityPolicyDTO;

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

    @Override
    public Optional<String> findActiveRoleNameById(long roleId) {
        List<String> rows = jdbcTemplate.queryForList(
                "SELECT role_name FROM roles WHERE role_id = ? AND is_active = TRUE",
                String.class,
                roleId);
        return rows.stream().findFirst();
    }

    @Override
    public List<RoleSecurityPolicyDTO> findRolePolicies() {
        String sql = """
                SELECT r.role_id,
                       r.role_name,
                       r.is_system,
                       COALESCE(rsp.mfa_mode, 'OFF') AS mfa_mode,
                       COALESCE(rsp.max_sessions, 0) AS max_sessions,
                       rsp.updated_at,
                       COUNT(DISTINCT CASE WHEN u.deleted_at IS NULL AND u.is_active = TRUE THEN u.user_id END) AS total_users,
                       COUNT(DISTINCT CASE WHEN u.deleted_at IS NULL AND u.is_active = TRUE AND mfa.is_verified = TRUE THEN u.user_id END) AS mfa_enabled_users
                FROM roles r
                LEFT JOIN role_security_policies rsp ON rsp.role_id = r.role_id
                LEFT JOIN users u ON u.role_id = r.role_id
                LEFT JOIN user_mfa_methods mfa ON mfa.user_id = u.user_id AND mfa.method = 'TOTP' AND mfa.is_verified = TRUE
                WHERE r.is_active = TRUE
                GROUP BY r.role_id, r.role_name, r.is_system, rsp.mfa_mode, rsp.max_sessions, rsp.updated_at
                ORDER BY r.role_id ASC
                """;
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Timestamp updatedAt = rs.getTimestamp("updated_at");
            return RoleSecurityPolicyDTO.builder()
                    .roleId(rs.getLong("role_id"))
                    .roleName(rs.getString("role_name"))
                    .isSystem(rs.getBoolean("is_system"))
                    .mfaMode(rs.getString("mfa_mode"))
                    .maxSessions(rs.getInt("max_sessions"))
                    .totalUsers(rs.getLong("total_users"))
                    .mfaEnabledUsers(rs.getLong("mfa_enabled_users"))
                    .updatedAt(updatedAt != null ? updatedAt.toLocalDateTime() : null)
                    .build();
        });
    }

    @Override
    public Optional<RoleSecurityPolicy> findRolePolicyByRoleId(long roleId) {
        String sql = """
                SELECT role_id, mfa_mode, max_sessions, created_at, created_by, updated_at, updated_by
                FROM role_security_policies
                WHERE role_id = ?
                """;
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            RoleSecurityPolicy policy = new RoleSecurityPolicy();
            policy.setRoleId(rs.getLong("role_id"));
            policy.setMfaMode(rs.getString("mfa_mode"));
            policy.setMaxSessions(rs.getInt("max_sessions"));
            Timestamp createdAt = rs.getTimestamp("created_at");
            policy.setCreatedAt(createdAt != null ? createdAt.toLocalDateTime() : null);
            Timestamp updatedAt = rs.getTimestamp("updated_at");
            policy.setUpdatedAt(updatedAt != null ? updatedAt.toLocalDateTime() : null);
            return policy;
        }, roleId).stream().findFirst();
    }

    @Override
    public void upsertRolePolicy(long roleId, String mfaMode, int maxSessions, Long userId) {
        String sql = """
                INSERT INTO role_security_policies (role_id, mfa_mode, max_sessions, created_by, updated_by)
                VALUES (?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    mfa_mode = VALUES(mfa_mode),
                    max_sessions = VALUES(max_sessions),
                    updated_by = VALUES(updated_by)
                """;
        jdbcTemplate.update(sql, roleId, mfaMode, maxSessions, userId, userId);
    }

    @Override
    public long countVerifiedMfaUsersByRoleId(long roleId) {
        Long count = jdbcTemplate.queryForObject("""
                SELECT COUNT(DISTINCT u.user_id)
                FROM users u
                INNER JOIN user_mfa_methods mfa ON mfa.user_id = u.user_id
                WHERE u.role_id = ?
                  AND u.deleted_at IS NULL
                  AND u.is_active = TRUE
                  AND mfa.method = 'TOTP'
                  AND mfa.is_verified = TRUE
                """, Long.class, roleId);
        return count != null ? count : 0L;
    }

    @Override
    public boolean isUserVerifiedMfa(long userId) {
        Integer count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM user_mfa_methods
                WHERE user_id = ? AND method = 'TOTP' AND is_verified = TRUE
                """, Integer.class, userId);
        return count != null && count > 0;
    }
}
