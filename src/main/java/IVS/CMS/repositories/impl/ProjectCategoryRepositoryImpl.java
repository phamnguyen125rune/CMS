package IVS.CMS.repositories.impl;

import IVS.CMS.domain.ProjectCategory;
import IVS.CMS.repositories.ProjectCategoryRepository;
import IVS.CMS.repositories.rowMapper.ProjectCategoryRowMapper;
import IVS.CMS.services.dto.response.ResProjectCategoryDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class ProjectCategoryRepositoryImpl implements ProjectCategoryRepository {

    private static final String INSERT_SQL = """
            INSERT INTO project_categories (
                category_name, slug, description, display_order, is_active,
                created_at, created_by, updated_at, updated_by
            ) VALUES (
                :categoryName, :slug, :description, :displayOrder, :isActive,
                :createdAt, :createdBy, :updatedAt, :updatedBy
            )
            """;

    private static final String UPDATE_SQL = """
            UPDATE project_categories
            SET category_name = :categoryName,
                slug = :slug,
                description = :description,
                display_order = :displayOrder,
                is_active = :isActive,
                updated_at = :updatedAt,
                updated_by = :updatedBy
            WHERE category_id = :categoryId
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;
    private final ProjectCategoryRowMapper mapperDb;

    @Override
    public ProjectCategory save(ProjectCategory category) {
        if (category.getCategoryId() == null || category.getCategoryId() == 0) {
            KeyHolder keyHolder = new GeneratedKeyHolder();
            jdbcTemplate.update(INSERT_SQL, mapperDb.toParams(category), keyHolder, new String[] { "category_id" });
            if (keyHolder.getKey() != null) {
                category.setCategoryId(keyHolder.getKey().longValue());
            }
        } else {
            jdbcTemplate.update(UPDATE_SQL, mapperDb.toParams(category));
        }
        return category;
    }

    @Override
    public Optional<ProjectCategory> findById(long id) {
        String sql = "SELECT * FROM project_categories WHERE category_id = :id";
        return jdbcTemplate.query(sql, new MapSqlParameterSource("id", id), mapperDb).stream().findFirst();
    }

    @Override
    public Optional<ProjectCategory> findByNameIgnoreCase(String name) {
        String sql = "SELECT * FROM project_categories WHERE LOWER(TRIM(category_name)) = LOWER(TRIM(:name)) LIMIT 1";
        return jdbcTemplate.query(sql, new MapSqlParameterSource("name", name), mapperDb).stream().findFirst();
    }

    @Override
    public List<ResProjectCategoryDTO> findAllWithCount(boolean activeOnly) {
        String sql = activeOnly
                ? """
                    SELECT c.category_id, c.category_name, c.slug, c.description,
                           c.display_order, c.is_active, c.created_at, c.created_by, c.updated_at, c.updated_by,
                           COUNT(p.project_id) AS project_count
                    FROM project_categories c
                    LEFT JOIN projects p ON p.category_id = c.category_id AND p.is_active = TRUE
                    WHERE c.is_active = TRUE
                    GROUP BY c.category_id, c.category_name, c.slug, c.description,
                             c.display_order, c.is_active, c.created_at, c.created_by, c.updated_at, c.updated_by
                    ORDER BY c.display_order ASC, c.category_name ASC
                    """
                : """
                    SELECT c.category_id, c.category_name, c.slug, c.description,
                           c.display_order, c.is_active, c.created_at, c.created_by, c.updated_at, c.updated_by,
                           COUNT(p.project_id) AS project_count
                    FROM project_categories c
                    LEFT JOIN projects p ON p.category_id = c.category_id
                    GROUP BY c.category_id, c.category_name, c.slug, c.description,
                             c.display_order, c.is_active, c.created_at, c.created_by, c.updated_at, c.updated_by
                    ORDER BY c.display_order ASC, c.category_name ASC
                    """;
        return jdbcTemplate.query(sql, new MapSqlParameterSource(), mapperDb.rowMapperForDTO());
    }

    @Override
    public boolean existsBySlug(String slug, Long excludeId) {
        String sql = excludeId == null
                ? "SELECT COUNT(1) FROM project_categories WHERE slug = :slug"
                : "SELECT COUNT(1) FROM project_categories WHERE slug = :slug AND category_id <> :excludeId";
        MapSqlParameterSource params = new MapSqlParameterSource("slug", slug);
        if (excludeId != null) {
            params.addValue("excludeId", excludeId);
        }
        Integer count = jdbcTemplate.queryForObject(sql, params, Integer.class);
        return count != null && count > 0;
    }

    @Override
    public long countProjectsUsing(long categoryId) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM projects WHERE category_id = :categoryId",
                new MapSqlParameterSource("categoryId", categoryId),
                Long.class);
        return count != null ? count : 0L;
    }

    @Override
    public int syncProjectCategoryName(long categoryId, String categoryName) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("categoryId", categoryId)
                .addValue("categoryName", categoryName);
        return jdbcTemplate.update(
                "UPDATE projects SET category = :categoryName WHERE category_id = :categoryId",
                params);
    }

    @Override
    public List<Long> findAllIdsOrdered() {
        String sql = "SELECT category_id FROM project_categories ORDER BY display_order ASC, category_id ASC";
        return jdbcTemplate.queryForList(sql, new MapSqlParameterSource(), Long.class);
    }

    @Override
    public void updateDisplayOrders(List<Long> orderedIds) {
        if (orderedIds == null || orderedIds.isEmpty()) {
            return;
        }
        MapSqlParameterSource[] batchParams = new MapSqlParameterSource[orderedIds.size()];
        for (int i = 0; i < orderedIds.size(); i++) {
            batchParams[i] = new MapSqlParameterSource()
                    .addValue("categoryId", orderedIds.get(i))
                    .addValue("displayOrder", i + 1);
        }
        jdbcTemplate.batchUpdate(
                "UPDATE project_categories SET display_order = :displayOrder WHERE category_id = :categoryId",
                batchParams);
    }

    @Override
    public int delete(long id) {
        return jdbcTemplate.update(
                "DELETE FROM project_categories WHERE category_id = :id",
                new MapSqlParameterSource("id", id));
    }
}
