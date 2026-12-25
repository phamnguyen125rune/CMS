package IVS.CMS.repositories.rowMapper;

import IVS.CMS.domain.JobApplicationCategory;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;

@Component
public class JobApplicationCategoryRowMapper implements RowMapper<JobApplicationCategory> {
    @Override
    public JobApplicationCategory mapRow(ResultSet rs, int rowNum) throws SQLException {
        JobApplicationCategory category = new JobApplicationCategory();
        category.setCategoryId(rs.getLong("category_id"));
        category.setCategoryName(rs.getString("category_name"));
        Timestamp created = rs.getTimestamp("created_at");
        Timestamp updated = rs.getTimestamp("updated_at");
        if (created != null) category.setCreatedAt(created.toLocalDateTime());
        if (updated != null) category.setUpdatedAt(updated.toLocalDateTime());
        return category;
    }
}
