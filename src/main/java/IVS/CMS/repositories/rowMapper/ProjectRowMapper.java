package IVS.CMS.repositories.rowMapper;

import IVS.CMS.domain.Project;
import IVS.CMS.services.dto.response.ResProjectListDTO;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;

@Component
public class ProjectRowMapper implements RowMapper<Project> {

    @Override
    public Project mapRow(ResultSet rs, int rowNum) throws SQLException {
        Project project = new Project();
        project.setProjectId(rs.getLong("project_id"));
        project.setTitle(rs.getString("title"));
        project.setSlug(rs.getString("slug"));
        project.setClientName(rs.getString("client_name"));
        project.setCategoryId(rs.getObject("category_id", Long.class));
        project.setCategory(rs.getString("category"));
        project.setYear(rs.getString("year"));
        project.setHeroImageUrl(rs.getString("hero_image_url"));
        project.setSummary(rs.getString("summary"));
        project.setContentJson(rs.getString("content_json"));
        project.setIsFeatured(rs.getObject("is_featured") != null && rs.getBoolean("is_featured"));
        project.setDisplayOrder(rs.getObject("display_order") != null ? rs.getInt("display_order") : 0);
        project.setIsActive(rs.getObject("is_active") == null || rs.getBoolean("is_active"));

        Timestamp createdAt = rs.getTimestamp("created_at");
        if (createdAt != null) {
            project.setCreatedAt(createdAt.toLocalDateTime());
        }
        project.setCreatedBy(rs.getObject("created_by", Long.class));

        Timestamp updatedAt = rs.getTimestamp("updated_at");
        if (updatedAt != null) {
            project.setUpdatedAt(updatedAt.toLocalDateTime());
        }
        project.setUpdatedBy(rs.getObject("updated_by", Long.class));

        return project;
    }

    public MapSqlParameterSource toParams(Project project) {
        return new MapSqlParameterSource()
                .addValue("projectId", project.getProjectId())
                .addValue("title", project.getTitle())
                .addValue("slug", project.getSlug())
                .addValue("clientName", project.getClientName())
                .addValue("categoryId", project.getCategoryId())
                .addValue("category", project.getCategory())
                .addValue("year", project.getYear())
                .addValue("heroImageUrl", project.getHeroImageUrl())
                .addValue("summary", project.getSummary())
                .addValue("contentJson", project.getContentJson())
                .addValue("isFeatured", Boolean.TRUE.equals(project.getIsFeatured()))
                .addValue("displayOrder", project.getDisplayOrder() != null ? project.getDisplayOrder() : 0)
                .addValue("isActive", project.getIsActive() == null || project.getIsActive())
                .addValue("createdAt", project.getCreatedAt())
                .addValue("createdBy", project.getCreatedBy())
                .addValue("updatedAt", project.getUpdatedAt())
                .addValue("updatedBy", project.getUpdatedBy());
    }

    public RowMapper<ResProjectListDTO> rowMapperForListDTO() {
        return (rs, rowNum) -> {
            ResProjectListDTO dto = new ResProjectListDTO();
            dto.setProjectId(rs.getLong("project_id"));
            dto.setTitle(rs.getString("title"));
            dto.setSlug(rs.getString("slug"));
            dto.setClientName(rs.getString("client_name"));
            dto.setCategoryId(rs.getObject("category_id", Long.class));
            dto.setCategory(rs.getString("category"));
            dto.setYear(rs.getString("year"));
            dto.setHeroImageUrl(rs.getString("hero_image_url"));
            dto.setSummary(rs.getString("summary"));
            dto.setIsFeatured(rs.getObject("is_featured") != null && rs.getBoolean("is_featured"));
            dto.setDisplayOrder(rs.getObject("display_order") != null ? rs.getInt("display_order") : 0);
            dto.setIsActive(rs.getObject("is_active") == null || rs.getBoolean("is_active"));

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
