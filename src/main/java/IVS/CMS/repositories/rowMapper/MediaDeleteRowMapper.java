package IVS.CMS.repositories.rowMapper;

import java.sql.ResultSet;
import java.sql.SQLException;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.stereotype.Component;

import IVS.CMS.domain.MediaDelete;

@Component
public class MediaDeleteRowMapper implements RowMapper<MediaDelete> {

    @Override
    public MediaDelete mapRow(ResultSet rs, int rowNum) throws SQLException {

        MediaDelete mediaDelete = new MediaDelete();

        mediaDelete.setDeleteId(rs.getLong("delete_id"));
        mediaDelete.setMediaId(rs.getLong("media_id"));
        mediaDelete.setUploadFile(rs.getString("upload_file"));
        mediaDelete.setResourceType(rs.getString("resource_type"));
        mediaDelete.setStatus(rs.getString("status"));
        mediaDelete.setRetryCount(rs.getInt("retry_count"));
        mediaDelete.setErrorMessage(rs.getString("error_message"));

        if (rs.getTimestamp("created_at") != null) {
            mediaDelete.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
        }

        if (rs.getTimestamp("updated_at") != null) {
            mediaDelete.setUpdatedAt(rs.getTimestamp("updated_at").toLocalDateTime());
        }

        if (rs.getTimestamp("completed_at") != null) {
            mediaDelete.setCompletedAt(rs.getTimestamp("completed_at").toLocalDateTime());
        }

        return mediaDelete;
    }

    public MapSqlParameterSource toParams(MediaDelete mediaDelete) {

        return new MapSqlParameterSource()
                .addValue("mediaId", mediaDelete.getMediaId())
                .addValue("uploadFile", mediaDelete.getUploadFile())
                .addValue("resourceType", mediaDelete.getResourceType());
    }
}