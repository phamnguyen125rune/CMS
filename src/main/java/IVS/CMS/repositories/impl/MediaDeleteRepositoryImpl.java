package IVS.CMS.repositories.impl;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import IVS.CMS.domain.MediaDelete;
import IVS.CMS.repositories.MediaDeleteRepository;
import IVS.CMS.repositories.rowMapper.MediaDeleteRowMapper;

@Repository
public class MediaDeleteRepositoryImpl implements MediaDeleteRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;
    private final MediaDeleteRowMapper mapper;

    public MediaDeleteRepositoryImpl(NamedParameterJdbcTemplate jdbcTemplate, MediaDeleteRowMapper mapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.mapper = mapper;
    }

    @Override
    public MediaDelete save(MediaDelete mediaDelete) {

        String sql = """
                INSERT INTO media_deletes (
                    media_id,
                    upload_file,
                    resource_type,
                    status
                )
                VALUES (
                    :mediaId,
                    :uploadFile,
                    :resourceType,
                    'PENDING'
                )
                """;

        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcTemplate.update(sql, mapper.toParams(mediaDelete), keyHolder, new String[] { "delete_id" });

        if (keyHolder.getKey() != null) {
            mediaDelete.setDeleteId(keyHolder.getKey().longValue());
        }

        mediaDelete.setStatus("PENDING");

        return mediaDelete;
    }

    @Override
    public Optional<MediaDelete> findById(long deleteId) {

        String sql = """
                SELECT *
                FROM media_deletes
                WHERE delete_id = :deleteId
                """;

        return jdbcTemplate.query(sql, new MapSqlParameterSource("deleteId", deleteId), mapper).stream().findFirst();
    }

    @Override
    public List<MediaDelete> findPending(int limit) {

        String sql = """
                SELECT *
                FROM media_deletes
                WHERE status = 'PENDING'
                ORDER BY created_at ASC
                LIMIT :limit
                """;

        return jdbcTemplate.query(sql, new MapSqlParameterSource("limit", Math.max(1, limit)), mapper);
    }

    @Override
    public boolean claim(long deleteId) {

        String sql = """
                UPDATE media_deletes
                SET status = 'PROCESSING'
                WHERE delete_id = :deleteId
                  AND status = 'PENDING'
                """;

        int updated = jdbcTemplate.update(sql, new MapSqlParameterSource("deleteId", deleteId));

        return updated == 1;
    }

    @Override
    public void markCompleted(long deleteId) {

        String sql = """
                UPDATE media_deletes
                SET status = 'COMPLETED',
                    completed_at = CURRENT_TIMESTAMP,
                    error_message = NULL
                WHERE delete_id = :deleteId
                """;

        jdbcTemplate.update(sql, new MapSqlParameterSource("deleteId", deleteId));
    }

    @Override
    public void markFailed(long deleteId, String errorMessage) {

        String sql = """
                UPDATE media_deletes
                SET status = 'FAILED',
                    retry_count = retry_count + 1,
                    error_message = :errorMessage
                WHERE delete_id = :deleteId
                """;

        jdbcTemplate.update(
                sql,
                new MapSqlParameterSource()
                        .addValue("deleteId", deleteId)
                        .addValue("errorMessage", errorMessage));
    }

    @Override
    public void retry(long deleteId, String errorMessage) {

        String sql = """
                UPDATE media_deletes
                SET status = 'PENDING',
                    retry_count = retry_count + 1,
                    error_message = :errorMessage
                WHERE delete_id = :deleteId
                  AND status = 'PROCESSING'
                """;

        jdbcTemplate.update(
                sql,
                new MapSqlParameterSource()
                        .addValue("deleteId", deleteId)
                        .addValue("errorMessage", errorMessage));
    }
}