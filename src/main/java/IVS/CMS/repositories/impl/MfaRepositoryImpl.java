package IVS.CMS.repositories.impl;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import IVS.CMS.domain.UserMfaMethod;
import IVS.CMS.repositories.MfaRepository;

@Repository
public class MfaRepositoryImpl implements MfaRepository {

    private static final String METHOD_TOTP = "TOTP";

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<UserMfaMethod> methodRowMapper = (rs, rowNum) -> {
        UserMfaMethod method = new UserMfaMethod();
        method.setId(rs.getLong("id"));
        method.setUserId(rs.getLong("user_id"));
        method.setMethod(rs.getString("method"));
        method.setSecretEncrypted(rs.getString("secret_encrypted"));
        method.setVerified(rs.getBoolean("is_verified"));
        method.setPrimary(rs.getBoolean("is_primary"));
        Timestamp verifiedAt = rs.getTimestamp("verified_at");
        method.setVerifiedAt(verifiedAt != null ? verifiedAt.toLocalDateTime() : null);
        Timestamp createdAt = rs.getTimestamp("created_at");
        method.setCreatedAt(createdAt != null ? createdAt.toLocalDateTime() : null);
        Timestamp updatedAt = rs.getTimestamp("updated_at");
        method.setUpdatedAt(updatedAt != null ? updatedAt.toLocalDateTime() : null);
        return method;
    };

    public MfaRepositoryImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<UserMfaMethod> findTotpMethodByUserId(long userId) {
        String sql = """
                SELECT id, user_id, method, secret_encrypted, is_verified, is_primary,
                       verified_at, created_at, updated_at
                FROM user_mfa_methods
                WHERE user_id = ? AND method = ?
                """;
        return jdbcTemplate.query(sql, methodRowMapper, userId, METHOD_TOTP).stream().findFirst();
    }

    @Override
    public void upsertTotpMethod(long userId, String secretEncrypted, boolean verified, Long actorId) {
        String sql = """
                INSERT INTO user_mfa_methods (
                    user_id, method, secret_encrypted, is_verified, is_primary,
                    verified_at, created_by, updated_by
                ) VALUES (?, ?, ?, ?, TRUE, IF(?, NOW(6), NULL), ?, ?)
                ON DUPLICATE KEY UPDATE
                    secret_encrypted = VALUES(secret_encrypted),
                    is_verified = VALUES(is_verified),
                    is_primary = VALUES(is_primary),
                    verified_at = VALUES(verified_at),
                    updated_by = VALUES(updated_by)
                """;
        jdbcTemplate.update(sql, userId, METHOD_TOTP, secretEncrypted, verified, verified, actorId, actorId);
    }

    @Override
    public void markTotpVerified(long userId, Long actorId) {
        String sql = """
                UPDATE user_mfa_methods
                SET is_verified = TRUE, is_primary = TRUE, verified_at = NOW(6), updated_by = ?
                WHERE user_id = ? AND method = ?
                """;
        jdbcTemplate.update(sql, actorId, userId, METHOD_TOTP);
    }

    @Override
    public void deleteAllMethodsByUserId(long userId) {
        jdbcTemplate.update("DELETE FROM user_mfa_methods WHERE user_id = ?", userId);
    }

    @Override
    public void replaceRecoveryCodes(long userId, List<String> codeHashes) {
        deleteRecoveryCodesByUserId(userId);
        if (codeHashes == null || codeHashes.isEmpty()) {
            return;
        }
        String sql = "INSERT INTO user_mfa_recovery_codes (user_id, code_hash) VALUES (?, ?)";
        for (String hash : codeHashes) {
            jdbcTemplate.update(sql, userId, hash);
        }
    }

    @Override
    public void deleteRecoveryCodesByUserId(long userId) {
        jdbcTemplate.update("DELETE FROM user_mfa_recovery_codes WHERE user_id = ?", userId);
    }

    @Override
    public int countUnusedRecoveryCodes(long userId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_mfa_recovery_codes WHERE user_id = ? AND used_at IS NULL",
                Integer.class,
                userId);
        return count != null ? count : 0;
    }

    @Override
    public boolean consumeRecoveryCode(long userId, String codeHash) {
        String sql = """
                UPDATE user_mfa_recovery_codes
                SET used_at = NOW(6)
                WHERE user_id = ? AND code_hash = ? AND used_at IS NULL
                LIMIT 1
                """;
        return jdbcTemplate.update(sql, userId, codeHash) > 0;
    }

    @Override
    public int enableEmailOtpForRole(long roleId, Long actorId) {
        String sql = """
                INSERT INTO user_mfa_methods (
                    user_id, method, secret_encrypted, is_verified, is_primary,
                    verified_at, created_by, updated_by
                )
                SELECT u.user_id, ?, 'EMAIL_OTP', TRUE, TRUE, NOW(6), ?, ?
                FROM users u
                WHERE u.role_id = ?
                  AND u.deleted_at IS NULL
                  AND u.is_active = TRUE
                ON DUPLICATE KEY UPDATE
                    secret_encrypted = 'EMAIL_OTP',
                    is_verified = TRUE,
                    is_primary = TRUE,
                    verified_at = COALESCE(verified_at, NOW(6)),
                    updated_by = VALUES(updated_by)
                """;
        return jdbcTemplate.update(sql, METHOD_TOTP, actorId, actorId, roleId);
    }

    @Override
    public int disableAllMethodsForRole(long roleId) {
        jdbcTemplate.update("""
                DELETE rc FROM user_mfa_recovery_codes rc
                INNER JOIN users u ON u.user_id = rc.user_id
                WHERE u.role_id = ?
                """, roleId);
        return jdbcTemplate.update("""
                DELETE mfa FROM user_mfa_methods mfa
                INNER JOIN users u ON u.user_id = mfa.user_id
                WHERE u.role_id = ?
                """, roleId);
    }
}
