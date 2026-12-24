package IVS.CMS.repositories.impl;

import IVS.CMS.domain.Project;
import IVS.CMS.repositories.ProjectRepository;
import IVS.CMS.repositories.rowMapper.ProjectRowMapper;
import IVS.CMS.services.dto.request.ReqProjectFilterDTO;
import IVS.CMS.services.dto.response.ResProjectListDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class ProjectRepositoryImpl implements ProjectRepository {

    private static final String INSERT_SQL = """
            INSERT INTO projects (
                title, slug, client_name, category_id, category, year, hero_image_url, summary,
                content_json, is_featured, display_order, is_active,
                created_at, created_by, updated_at, updated_by
            ) VALUES (
                :title, :slug, :clientName, :categoryId, :category, :year, :heroImageUrl, :summary,
                :contentJson, :isFeatured, :displayOrder, :isActive,
                :createdAt, :createdBy, :updatedAt, :updatedBy
            )
            """;

    private static final String UPDATE_SQL = """
            UPDATE projects
            SET title = :title,
                slug = :slug,
                client_name = :clientName,
                category_id = :categoryId,
                category = :category,
                year = :year,
                hero_image_url = :heroImageUrl,
                summary = :summary,
                content_json = :contentJson,
                is_featured = :isFeatured,
                display_order = :displayOrder,
                is_active = :isActive,
                updated_at = :updatedAt,
                updated_by = :updatedBy
            WHERE project_id = :projectId
            """;

    private static final String LIST_SELECT_SQL = """
            SELECT project_id, title, slug, client_name, category_id, category, year, hero_image_url, summary,
                   is_featured, display_order, is_active, created_at, created_by, updated_at, updated_by
            FROM projects
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;
    private final ProjectRowMapper mapperDb;

    @Override
    public Project save(Project project) {
        if (project.getProjectId() == null || project.getProjectId() == 0) {
            KeyHolder keyHolder = new GeneratedKeyHolder();
            jdbcTemplate.update(INSERT_SQL, mapperDb.toParams(project), keyHolder, new String[] { "project_id" });
            if (keyHolder.getKey() != null) {
                project.setProjectId(keyHolder.getKey().longValue());
            }
        } else {
            jdbcTemplate.update(UPDATE_SQL, mapperDb.toParams(project));
        }
        return project;
    }

    @Override
    public Optional<Project> findById(long id) {
        String sql = "SELECT * FROM projects WHERE project_id = :id";
        return jdbcTemplate.query(sql, new MapSqlParameterSource("id", id), mapperDb).stream().findFirst();
    }

    @Override
    public Optional<String> findTitleById(long id) {
        String sql = "SELECT title FROM projects WHERE project_id = :id";
        List<String> titles = jdbcTemplate.query(
                sql,
                new MapSqlParameterSource("id", id),
                (rs, rowNum) -> rs.getString("title"));
        return titles.stream().findFirst();
    }

    @Override
    public Optional<Project> findActiveById(long id) {
        String sql = "SELECT * FROM projects WHERE project_id = :id AND is_active = TRUE";
        return jdbcTemplate.query(sql, new MapSqlParameterSource("id", id), mapperDb).stream().findFirst();
    }

    @Override
    public Optional<Project> findActiveBySlug(String slug) {
        String sql = "SELECT * FROM projects WHERE slug = :slug AND is_active = TRUE";
        return jdbcTemplate.query(sql, new MapSqlParameterSource("slug", slug), mapperDb).stream().findFirst();
    }

    @Override
    public List<ResProjectListDTO> findAll(ReqProjectFilterDTO filter, int limit, int offset) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String whereClause = buildFilterCondition(filter, params);
        String sql = LIST_SELECT_SQL + whereClause + " ORDER BY display_order ASC, project_id DESC LIMIT :limit OFFSET :offset";
        params.addValue("limit", limit);
        params.addValue("offset", offset);
        return jdbcTemplate.query(sql, params, mapperDb.rowMapperForListDTO());
    }

    @Override
    public long count(ReqProjectFilterDTO filter) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String whereClause = buildFilterCondition(filter, params);
        Long total = jdbcTemplate.queryForObject("SELECT COUNT(1) FROM projects" + whereClause, params, Long.class);
        return total != null ? total : 0L;
    }

    @Override
    public List<ResProjectListDTO> findRelatedActive(long excludeProjectId, String category, int limit) {
        String sql = LIST_SELECT_SQL + """
                 WHERE is_active = TRUE
                   AND project_id <> :excludeId
                 ORDER BY CASE WHEN category = :category THEN 0 ELSE 1 END,
                          display_order ASC,
                          project_id DESC
                 LIMIT :limit
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("excludeId", excludeProjectId)
                .addValue("category", category != null ? category : "")
                .addValue("limit", limit);
        return jdbcTemplate.query(sql, params, mapperDb.rowMapperForListDTO());
    }

    @Override
    public List<String> findCategories(boolean activeOnly) {
        String sql = activeOnly
                ? """
                    SELECT DISTINCT category
                    FROM projects
                    WHERE is_active = TRUE AND category IS NOT NULL AND TRIM(category) <> ''
                    ORDER BY category ASC
                    """
                : """
                    SELECT DISTINCT category
                    FROM projects
                    WHERE category IS NOT NULL AND TRIM(category) <> ''
                    ORDER BY category ASC
                    """;
        return jdbcTemplate.queryForList(sql, new MapSqlParameterSource(), String.class);
    }

    @Override
    public boolean existsBySlug(String slug) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM projects WHERE slug = :slug",
                new MapSqlParameterSource("slug", slug),
                Integer.class);
        return count != null && count > 0;
    }

    @Override
    public boolean existsBySlugForUpdate(long id, String slug) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("slug", slug)
                .addValue("id", id);
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM projects WHERE slug = :slug AND project_id <> :id",
                params,
                Integer.class);
        return count != null && count > 0;
    }

    @Override
    public int updateFlags(long id, Boolean isActive, Boolean isFeatured, Integer displayOrder, Long updatedBy) {
        StringBuilder sql = new StringBuilder("UPDATE projects SET updated_at = :updatedAt, updated_by = :updatedBy");
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", id)
                .addValue("updatedAt", LocalDateTime.now())
                .addValue("updatedBy", updatedBy);

        if (isActive != null) {
            sql.append(", is_active = :isActive");
            params.addValue("isActive", isActive);
        }
        if (isFeatured != null) {
            sql.append(", is_featured = :isFeatured");
            params.addValue("isFeatured", isFeatured);
        }
        if (displayOrder != null) {
            sql.append(", display_order = :displayOrder");
            params.addValue("displayOrder", displayOrder);
        }
        sql.append(" WHERE project_id = :id");

        return jdbcTemplate.update(sql.toString(), params);
    }

    @Override
    public int delete(long id) {
        return jdbcTemplate.update("DELETE FROM projects WHERE project_id = :id", new MapSqlParameterSource("id", id));
    }

    private String buildFilterCondition(ReqProjectFilterDTO filter, MapSqlParameterSource params) {
        StringBuilder condition = new StringBuilder(" WHERE 1=1");
        if (filter == null) {
            return condition.toString();
        }
        if (filter.getSearch() != null && !filter.getSearch().trim().isEmpty()) {
            condition.append(" AND (title LIKE :search OR slug LIKE :search OR client_name LIKE :search OR summary LIKE :search)");
            params.addValue("search", "%" + filter.getSearch().trim() + "%");
        }
        if (filter.getCategory() != null) {
            String category = filter.getCategory().trim();
            if (!category.isEmpty()
                    && !"Tất cả".equalsIgnoreCase(category)
                    && !"ALL".equalsIgnoreCase(category)) {
                condition.append(" AND category = :category");
                params.addValue("category", category);
            }
        }
        if (filter.getIsActive() != null) {
            condition.append(" AND is_active = :isActive");
            params.addValue("isActive", filter.getIsActive());
        }
        if (filter.getIsFeatured() != null) {
            condition.append(" AND is_featured = :isFeatured");
            params.addValue("isFeatured", filter.getIsFeatured());
        }
        return condition.toString();
    }
}
