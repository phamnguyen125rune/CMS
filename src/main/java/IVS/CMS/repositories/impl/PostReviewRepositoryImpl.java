// Đường dẫn: main/java/IVS/CMS/repositories/impl/PostReviewRepositoryImpl.java
package IVS.CMS.repositories.impl;

import java.util.List;
import java.util.Locale;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import IVS.CMS.domain.PostReview;
import IVS.CMS.services.dto.response.ResPostReviewDTO;
import IVS.CMS.repositories.PostReviewRepository;
import IVS.CMS.repositories.rowMapper.PostReviewRowMapper;

@Repository
public class PostReviewRepositoryImpl implements PostReviewRepository {

    private static final String INSERT_SQL = """
                INSERT INTO post_reviews (post_id, reviewer_id, action, comment, created_at, updated_at, updated_by)
                VALUES (:postId, :reviewerId, :action, :comment, :createdAt, :updatedAt, :updatedBy)
            """;

    private final NamedParameterJdbcTemplate jdbcTemplate;
    private final PostReviewRowMapper mapperDb;

    public PostReviewRepositoryImpl(NamedParameterJdbcTemplate jdbcTemplate, PostReviewRowMapper mapperDb) {
        this.jdbcTemplate = jdbcTemplate;
        this.mapperDb = mapperDb;
    }

    @Override
    public PostReview save(PostReview postReview) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(INSERT_SQL, mapperDb.toParams(postReview), keyHolder, new String[] { "review_id" });
        if (keyHolder.getKey() != null) {
            postReview.setReviewId(keyHolder.getKey().longValue());
        }
        return postReview;
    }

    @Override
    public List<PostReview> saveAll(List<PostReview> postReviews) {
        if (postReviews == null || postReviews.isEmpty()) {
            return List.of();
        }
        MapSqlParameterSource[] batchParams = postReviews.stream()
                .map(mapperDb::toParams)
                .toArray(MapSqlParameterSource[]::new);
        jdbcTemplate.batchUpdate(INSERT_SQL, batchParams);
        return postReviews;
    }

    @Override
    public List<ResPostReviewDTO> findDTOByPostId(long postId) {
        String sql = """
                SELECT pr.*, u.full_name, u.avatar_url
                FROM post_reviews pr
                LEFT JOIN users u ON pr.reviewer_id = u.user_id
                WHERE pr.post_id = :postId
                ORDER BY pr.created_at DESC, pr.review_id DESC
                """;

        return jdbcTemplate.query(sql, new MapSqlParameterSource("postId", postId), (rs, rowNum) -> {
            ResPostReviewDTO dto = new ResPostReviewDTO();
            dto.setReviewId(rs.getLong("review_id"));
            dto.setPostId(rs.getLong("post_id"));

            if (rs.getString("action") != null) {
                dto.setAction(
                        IVS.CMS.domain.constants.PostReviewActionEnum.valueOf(
                                rs.getString("action").toUpperCase(Locale.ROOT)));
            }
            dto.setComment(rs.getString("comment"));
            if (rs.getTimestamp("created_at") != null) {
                dto.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
            }
            if (rs.getTimestamp("updated_at") != null) {
                dto.setUpdatedAt(rs.getTimestamp("updated_at").toLocalDateTime());
            }

            Long reviewerId = rs.getObject("reviewer_id", Long.class);
            if (reviewerId != null) {
                dto.setReviewerId(reviewerId);
                dto.setReviewerName(rs.getString("full_name"));
                dto.setReviewer(new ResPostReviewDTO.ReviewerInfo(
                        reviewerId,
                        rs.getString("full_name"),
                        rs.getString("avatar_url")));
            }

            return dto;
        });
    }

}