package IVS.CMS.repositories.impl;

import IVS.CMS.domain.AboutPage;
import IVS.CMS.repositories.AboutPageRepository;
import IVS.CMS.repositories.rowMapper.AboutPageRowMapper;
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
public class AboutPageRepositoryImpl implements AboutPageRepository {

    private final JdbcTemplate jdbcTemplate;
    private final AboutPageRowMapper rowMapper;

    @Override
    public Optional<AboutPage> findFirst() {
        List<AboutPage> list = jdbcTemplate.query(
                "SELECT * FROM about_page ORDER BY about_id ASC LIMIT 1",
                rowMapper);
        return list.stream().findFirst();
    }

    @Override
    public AboutPage save(AboutPage page) {
        String sql = "INSERT INTO about_page (content_json, created_at, created_by) VALUES (?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        LocalDateTime now = LocalDateTime.now();

        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, page.getContentJson());
            ps.setTimestamp(2, Timestamp.valueOf(now));
            ps.setObject(3, page.getCreatedBy());
            return ps;
        }, keyHolder);

        if (keyHolder.getKey() != null) {
            page.setAboutId(keyHolder.getKey().longValue());
        }
        page.setCreatedAt(now);
        return page;
    }

    @Override
    public AboutPage update(AboutPage page) {
        String sql = "UPDATE about_page SET content_json = ?, updated_at = ?, updated_by = ? WHERE about_id = ?";
        LocalDateTime now = LocalDateTime.now();

        jdbcTemplate.update(sql,
                page.getContentJson(),
                Timestamp.valueOf(now),
                page.getUpdatedBy(),
                page.getAboutId());

        page.setUpdatedAt(now);
        return page;
    }
}
