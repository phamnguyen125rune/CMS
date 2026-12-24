package IVS.CMS.repositories.impl;

import IVS.CMS.domain.LegalPage;
import IVS.CMS.repositories.LegalPageRepository;
import IVS.CMS.repositories.rowMapper.LegalPageRowMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class LegalPageRepositoryImpl implements LegalPageRepository {
    private final JdbcTemplate jdbcTemplate;
    private final LegalPageRowMapper pageRowMapper;

    @Override
    public Optional<LegalPage> findPage(String pageKey) {
        LegalPageTable table = LegalPageTable.forKey(pageKey);
        List<LegalPage> pages = jdbcTemplate.query(
                "SELECT * FROM " + table.tableName + " ORDER BY " + table.idColumn + " ASC LIMIT 1",
                (rs, rowNum) -> pageRowMapper.mapRow(rs, rowNum, pageKey, table.idColumn));
        return pages.stream().findFirst();
    }

    @Override
    public LegalPage insert(LegalPage page) {
        LegalPageTable table = LegalPageTable.forKey(page.getPageKey());
        LocalDateTime now = LocalDateTime.now();
        String sql = "INSERT INTO " + table.tableName
                + " (content_json, created_at, created_by) VALUES (?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, page.getContentJson());
            statement.setTimestamp(2, Timestamp.valueOf(now));
            statement.setObject(3, page.getCreatedBy());
            return statement;
        }, keyHolder);

        page.setPageId(requireGeneratedId(keyHolder));
        page.setCreatedAt(now);
        return page;
    }

    @Override
    public LegalPage update(LegalPage page) {
        LegalPageTable table = LegalPageTable.forKey(page.getPageKey());
        LocalDateTime now = LocalDateTime.now();
        jdbcTemplate.update(
                "UPDATE " + table.tableName
                        + " SET content_json = ?, updated_at = ?, updated_by = ? WHERE " + table.idColumn + " = ?",
                page.getContentJson(),
                Timestamp.valueOf(now),
                page.getUpdatedBy(),
                page.getPageId());
        page.setUpdatedAt(now);
        return page;
    }

    private Long requireGeneratedId(KeyHolder keyHolder) {
        if (keyHolder.getKey() == null) {
            throw new IllegalStateException("Database did not return a generated page ID.");
        }
        return keyHolder.getKey().longValue();
    }

    private static final class LegalPageTable {
        private final String tableName;
        private final String idColumn;

        private LegalPageTable(String tableName, String idColumn) {
            this.tableName = tableName;
            this.idColumn = idColumn;
        }

        private static LegalPageTable forKey(String pageKey) {
            return switch (pageKey) {
                case "privacy" -> new LegalPageTable("privacy_policy_page", "privacy_policy_id");
                case "terms" -> new LegalPageTable("terms_of_use_page", "terms_of_use_id");
                default -> throw new IllegalArgumentException("Unsupported legal page key.");
            };
        }
    }
}
