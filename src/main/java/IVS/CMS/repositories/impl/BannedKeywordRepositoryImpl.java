package IVS.CMS.repositories.impl;

import java.sql.Timestamp;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import IVS.CMS.domain.BannedKeyword;
import IVS.CMS.repositories.BannedKeywordRepository;
import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class BannedKeywordRepositoryImpl implements BannedKeywordRepository {

    private final JdbcTemplate jdbcTemplate;

    private static final RowMapper<BannedKeyword> ROW_MAPPER = (rs, rowNum) -> {
        Timestamp createdTs = rs.getTimestamp("created_at");
        return new BannedKeyword(
                rs.getLong("id"),
                rs.getString("keyword"),
                rs.getString("match_type"),
                rs.getString("action"),
                rs.getBoolean("is_active"),
                createdTs != null ? createdTs.toLocalDateTime() : null);
    };

    @Override
    public void ensureTableExists() {
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS banned_keywords (
                    id INTEGER UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
                    keyword VARCHAR(100) NOT NULL UNIQUE,
                    match_type ENUM('EXACT', 'CONTAINS') NOT NULL DEFAULT 'CONTAINS',
                    action ENUM('AUTO_SPAM', 'BLOCK', 'MASK') NOT NULL DEFAULT 'AUTO_SPAM',
                    is_active BOOLEAN NOT NULL DEFAULT TRUE,
                    created_at DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
    }

    @Override
    public List<BannedKeyword> findAll() {
        return jdbcTemplate.query(
                "SELECT id, keyword, match_type, action, is_active, created_at FROM banned_keywords ORDER BY id DESC",
                ROW_MAPPER);
    }

    @Override
    public List<BannedKeyword> findAllActive() {
        return jdbcTemplate.query(
                "SELECT id, keyword, match_type, action, is_active, created_at FROM banned_keywords WHERE is_active = TRUE",
                ROW_MAPPER);
    }

    @Override
    public void save(BannedKeyword bannedKeyword) {
        jdbcTemplate.update(
                "INSERT INTO banned_keywords (keyword, match_type, action, is_active) VALUES (?, ?, ?, ?)",
                bannedKeyword.getKeyword(),
                bannedKeyword.getMatchType(),
                bannedKeyword.getAction(),
                bannedKeyword.getIsActive() != null ? bannedKeyword.getIsActive() : Boolean.TRUE);
    }

    @Override
    public void toggleActive(long id) {
        jdbcTemplate.update("UPDATE banned_keywords SET is_active = NOT is_active WHERE id = ?", id);
    }

    @Override
    public void deleteById(long id) {
        jdbcTemplate.update("DELETE FROM banned_keywords WHERE id = ?", id);
    }
}
