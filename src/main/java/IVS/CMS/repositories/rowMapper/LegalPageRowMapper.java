package IVS.CMS.repositories.rowMapper;

import IVS.CMS.domain.LegalPage;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;

@Component
public class LegalPageRowMapper {
    public LegalPage mapRow(ResultSet rs, int rowNum, String pageKey, String idColumn) throws SQLException {
        LegalPage page = new LegalPage();
        page.setPageKey(pageKey);
        page.setPageId(rs.getLong(idColumn));
        page.setContentJson(rs.getString("content_json"));

        Timestamp createdAt = rs.getTimestamp("created_at");
        page.setCreatedAt(createdAt == null ? null : createdAt.toLocalDateTime());
        page.setCreatedBy(rs.getObject("created_by", Long.class));

        Timestamp updatedAt = rs.getTimestamp("updated_at");
        page.setUpdatedAt(updatedAt == null ? null : updatedAt.toLocalDateTime());
        page.setUpdatedBy(rs.getObject("updated_by", Long.class));
        return page;
    }
}
