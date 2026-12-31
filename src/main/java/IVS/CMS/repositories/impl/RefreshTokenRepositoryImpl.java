package IVS.CMS.repositories.impl;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import IVS.CMS.domain.RefreshToken;
import IVS.CMS.repositories.RefreshTokenRepository;

@Repository
public class RefreshTokenRepositoryImpl implements RefreshTokenRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public RefreshTokenRepositoryImpl(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final RowMapper<RefreshToken> rowMapper = new RowMapper<RefreshToken>() {
        @Override
        public RefreshToken mapRow(ResultSet rs, int rowNum) throws SQLException {
            RefreshToken token = new RefreshToken();
            token.setRefreshTokenId(rs.getLong("refresh_token_id"));
            token.setUserId(rs.getLong("user_id"));
            token.setToken(rs.getString("token"));
            token.setTokenFamilyId(rs.getString("token_family_id"));
            token.setDeviceId(rs.getString("device_id"));
            token.setDeviceName(rs.getString("device_name"));
            token.setIpAddress(rs.getString("ip_address"));
            token.setUserAgent(rs.getString("user_agent"));

            Timestamp expiredAt = rs.getTimestamp("expired_at");
            if (expiredAt != null) {
                token.setExpiredAt(expiredAt.toLocalDateTime());
            }
            Timestamp createdAt = rs.getTimestamp("created_at");
            if (createdAt != null) {
                token.setCreatedAt(createdAt.toLocalDateTime());
            }
            Timestamp lastUsedAt = rs.getTimestamp("last_used_at");
            if (lastUsedAt != null) {
                token.setLastUsedAt(lastUsedAt.toLocalDateTime());
            }
            Timestamp revokedAt = rs.getTimestamp("revoked_at");
            if (revokedAt != null) {
                token.setRevokedAt(revokedAt.toLocalDateTime());
            }
            long replacedBy = rs.getLong("replaced_by_id");
            token.setReplacedById(rs.wasNull() ? null : replacedBy);
            return token;
        }
    };

    @Override
    public long save(RefreshToken refreshToken) {
        String sql = """
                    INSERT INTO refresh_tokens (
                        user_id, token, token_family_id, device_id, device_name,
                        ip_address, user_agent, expired_at, last_used_at, created_at, created_by
                    ) VALUES (
                        :userId, :token, :tokenFamilyId, :deviceId, :deviceName,
                        :ipAddress, :userAgent, :expiredAt, NOW(6), NOW(6), :createdBy
                    )
                """;

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("userId", refreshToken.getUserId())
                .addValue("token", refreshToken.getToken())
                .addValue("tokenFamilyId", refreshToken.getTokenFamilyId())
                .addValue("deviceId", refreshToken.getDeviceId())
                .addValue("deviceName", refreshToken.getDeviceName())
                .addValue("ipAddress", refreshToken.getIpAddress())
                .addValue("userAgent", refreshToken.getUserAgent())
                .addValue("expiredAt", refreshToken.getExpiredAt())
                .addValue("createdBy", refreshToken.getCreatedBy());

        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(sql, params, keyHolder, new String[] { "refresh_token_id" });
        Number key = keyHolder.getKey();
        return key != null ? key.longValue() : 0L;
    }

    @Override
    public Optional<RefreshToken> findByTokenAndEmail(String token, String email) {
        String sql = """
                    SELECT rt.*
                    FROM refresh_tokens rt
                    INNER JOIN users u ON rt.user_id = u.user_id
                    WHERE rt.token = :token
                      AND u.email = :email
                      AND u.deleted_at IS NULL
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("token", token)
                .addValue("email", email);

        return jdbcTemplate.query(sql, params, rowMapper).stream().findFirst();
    }

    @Override
    public List<RefreshToken> findActiveByUserId(long userId) {
        String sql = """
                    SELECT rt.*
                    FROM refresh_tokens rt
                    WHERE rt.user_id = :userId
                      AND rt.revoked_at IS NULL
                      AND rt.expired_at > NOW(6)
                    ORDER BY COALESCE(rt.last_used_at, rt.created_at) DESC, rt.refresh_token_id DESC
                """;
        return jdbcTemplate.query(sql, new MapSqlParameterSource("userId", userId), rowMapper);
    }

    @Override
    public Optional<RefreshToken> findByIdAndUserId(long refreshTokenId, long userId) {
        String sql = """
                    SELECT rt.*
                    FROM refresh_tokens rt
                    WHERE rt.refresh_token_id = :refreshTokenId
                      AND rt.user_id = :userId
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("refreshTokenId", refreshTokenId)
                .addValue("userId", userId);
        return jdbcTemplate.query(sql, params, rowMapper).stream().findFirst();
    }

    @Override
    public void markReplaced(long refreshTokenId, long replacedById, Long updatedBy) {
        String sql = """
                    UPDATE refresh_tokens
                    SET revoked_at = NOW(6), replaced_by_id = :replacedById, updated_at = NOW(6), updated_by = :updatedBy
                    WHERE refresh_token_id = :refreshTokenId
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("refreshTokenId", refreshTokenId)
                .addValue("replacedById", replacedById)
                .addValue("updatedBy", updatedBy);
        jdbcTemplate.update(sql, params);
    }

    @Override
    public void revokeById(long refreshTokenId, Long updatedBy) {
        String sql = """
                    UPDATE refresh_tokens
                    SET revoked_at = NOW(6), updated_at = NOW(6), updated_by = :updatedBy
                    WHERE refresh_token_id = :refreshTokenId
                      AND revoked_at IS NULL
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("refreshTokenId", refreshTokenId)
                .addValue("updatedBy", updatedBy);
        jdbcTemplate.update(sql, params);
    }

    @Override
    public void revokeFamily(String tokenFamilyId, Long updatedBy) {
        if (tokenFamilyId == null || tokenFamilyId.isBlank()) {
            return;
        }
        String sql = """
                    UPDATE refresh_tokens
                    SET revoked_at = NOW(6), updated_at = NOW(6), updated_by = :updatedBy
                    WHERE token_family_id = :tokenFamilyId
                      AND revoked_at IS NULL
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("tokenFamilyId", tokenFamilyId)
                .addValue("updatedBy", updatedBy);
        jdbcTemplate.update(sql, params);
    }

    @Override
    public int revokeOtherSessions(long userId, String keepDeviceId, String keepToken, Long updatedBy) {
        StringBuilder sql = new StringBuilder("""
                    UPDATE refresh_tokens
                    SET revoked_at = NOW(6), updated_at = NOW(6), updated_by = :updatedBy
                    WHERE user_id = :userId
                      AND revoked_at IS NULL
                """);
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("userId", userId)
                .addValue("updatedBy", updatedBy);
        if (keepToken != null && !keepToken.isBlank()) {
            sql.append(" AND token <> :keepToken ");
            params.addValue("keepToken", keepToken);
        } else if (keepDeviceId != null && !keepDeviceId.isBlank()) {
            sql.append(" AND (device_id IS NULL OR device_id <> :keepDeviceId) ");
            params.addValue("keepDeviceId", keepDeviceId);
        }
        return jdbcTemplate.update(sql.toString(), params);
    }

    @Override
    public int revokeAllActive(Long exceptUserId, String exceptDeviceId, Long updatedBy) {
        StringBuilder sql = new StringBuilder("""
                    UPDATE refresh_tokens
                    SET revoked_at = NOW(6), updated_at = NOW(6), updated_by = :updatedBy
                    WHERE revoked_at IS NULL
                """);
        MapSqlParameterSource params = new MapSqlParameterSource("updatedBy", updatedBy);
        if (exceptUserId != null && exceptDeviceId != null && !exceptDeviceId.isBlank()) {
            sql.append(" AND NOT (user_id = :exceptUserId AND device_id = :exceptDeviceId) ");
            params.addValue("exceptUserId", exceptUserId).addValue("exceptDeviceId", exceptDeviceId);
        }
        return jdbcTemplate.update(sql.toString(), params);
    }

    @Override
    public void deleteByUserId(long userId) {
        String sql = "DELETE FROM refresh_tokens WHERE user_id = :userId";
        jdbcTemplate.update(sql, new MapSqlParameterSource("userId", userId));
    }

    @Override
    public void deleteByUserIds(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }
        String sql = "DELETE FROM refresh_tokens WHERE user_id IN (:userIds)";
        jdbcTemplate.update(sql, new MapSqlParameterSource("userIds", userIds));
    }
}
