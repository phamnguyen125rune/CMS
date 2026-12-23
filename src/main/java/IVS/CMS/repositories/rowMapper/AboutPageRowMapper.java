package IVS.CMS.repositories.rowMapper;

import IVS.CMS.domain.AboutPage;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;

@Component
public class AboutPageRowMapper implements RowMapper<AboutPage> {

    @Override
    public AboutPage mapRow(ResultSet rs, int rowNum) throws SQLException {
        AboutPage page = new AboutPage();
        page.setAboutId(rs.getLong("about_id"));
        page.setContentJson(rs.getString("content_json"));

        Timestamp createdAt = rs.getTimestamp("created_at");
        if (createdAt != null) {
            page.setCreatedAt(createdAt.toLocalDateTime());
        }
        page.setCreatedBy(rs.getObject("created_by", Long.class));

        Timestamp updatedAt = rs.getTimestamp("updated_at");
        if (updatedAt != null) {
            page.setUpdatedAt(updatedAt.toLocalDateTime());
        }
        page.setUpdatedBy(rs.getObject("updated_by", Long.class));

        return page;
    }
}
