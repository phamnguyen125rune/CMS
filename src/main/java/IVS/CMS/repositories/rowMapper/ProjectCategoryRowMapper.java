package IVS.CMS.repositories.rowMapper;

import IVS.CMS.domain.ProjectCategory;
import IVS.CMS.services.dto.response.ResProjectCategoryDTO;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;

@Component
public class ProjectCategoryRowMapper implements RowMapper<ProjectCategory> {

    @Override
    public ProjectCategory mapRow(ResultSet rs, int rowNum) throws SQLException {
        ProjectCategory category = new ProjectCategory();
        category.setCategoryId(rs.getLong("category_id"));
        category.setCategoryName(rs.getString("category_name"));
        category.setSlug(rs.getString("slug"));
        category.setDescription(rs.getString("description"));
        category.setDisplayOrder(rs.getObject("display_order") != null ? rs.getInt("display_order") : 0);
        category.setIsActive(rs.getObject("is_active") == null || rs.getBoolean("is_active"));

        Timestamp createdAt = rs.getTimestamp("created_at");
        if (createdAt != null) {
            category.setCreatedAt(createdAt.toLocalDateTime());
        }
        category.setCreatedBy(rs.getObject("created_by", Long.class));

        Timestamp updatedAt = rs.getTimestamp("updated_at");
        if (updatedAt != null) {
            category.setUpdatedAt(updatedAt.toLocalDateTime());
        }
        category.setUpdatedBy(rs.getObject("updated_by", Long.class));

        return category;
    }

    public MapSqlParameterSource toParams(ProjectCategory category) {
        return new MapSqlParameterSource()
                .addValue("categoryId", category.getCategoryId())
                .addValue("categoryName", category.getCategoryName())
                .addValue("slug", category.getSlug())
                .addValue("description", category.getDescription())
                .addValue("displayOrder", category.getDisplayOrder() != null ? category.getDisplayOrder() : 0)
                .addValue("isActive", category.getIsActive() == null || category.getIsActive())
                .addValue("createdAt", category.getCreatedAt())
                .addValue("createdBy", category.getCreatedBy())
                .addValue("updatedAt", category.getUpdatedAt())
                .addValue("updatedBy", category.getUpdatedBy());
    }

    public RowMapper<ResProjectCategoryDTO> rowMapperForDTO() {
        return (rs, rowNum) -> {
            ResProjectCategoryDTO dto = new ResProjectCategoryDTO();
            dto.setCategoryId(rs.getLong("category_id"));
            dto.setCategoryName(rs.getString("category_name"));
            dto.setSlug(rs.getString("slug"));
            dto.setDescription(rs.getString("description"));
            dto.setDisplayOrder(rs.getObject("display_order") != null ? rs.getInt("display_order") : 0);
            dto.setIsActive(rs.getObject("is_active") == null || rs.getBoolean("is_active"));
            dto.setProjectCount(rs.getObject("project_count") != null ? rs.getLong("project_count") : 0L);

            Timestamp createdAt = rs.getTimestamp("created_at");
            if (createdAt != null) {
                dto.setCreatedAt(createdAt.toLocalDateTime());
            }
            dto.setCreatedBy(rs.getObject("created_by", Long.class));

            Timestamp updatedAt = rs.getTimestamp("updated_at");
            if (updatedAt != null) {
                dto.setUpdatedAt(updatedAt.toLocalDateTime());
            }
            dto.setUpdatedBy(rs.getObject("updated_by", Long.class));

            return dto;
        };
    }
}
