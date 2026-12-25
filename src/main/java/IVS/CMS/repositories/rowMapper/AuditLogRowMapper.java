package IVS.CMS.repositories.rowMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

import IVS.CMS.services.dto.response.ResAuditLogDTO;

@Component
public class AuditLogRowMapper implements RowMapper<ResAuditLogDTO> {

    private final ObjectMapper objectMapper;

    public AuditLogRowMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public ResAuditLogDTO mapRow(ResultSet rs, int rowNum) throws SQLException {
        ResAuditLogDTO dto = new ResAuditLogDTO();
        dto.setLogId(rs.getLong("log_id"));

        Object userIdObj = rs.getObject("user_id");
        if (userIdObj != null) {
            dto.setUserId(((Number) userIdObj).longValue());
        }

        dto.setDeviceId(rs.getString("device_id"));
        dto.setIpAddress(rs.getString("ip_address"));
        dto.setUserAgent(rs.getString("user_agent"));

        dto.setEntityType(rs.getString("entity_type"));

        Object entityIdObj = rs.getObject("entity_id");
        if (entityIdObj != null) {
            dto.setEntityId(((Number) entityIdObj).intValue());
        }

        dto.setAction(rs.getString("action"));
        dto.setOldValue(formatJsonValue(rs.getString("old_value")));
        dto.setNewValue(formatJsonValue(rs.getString("new_value")));

        Timestamp createdAt = rs.getTimestamp("created_at");
        if (createdAt != null) {
            dto.setCreatedAt(createdAt.toLocalDateTime());
        }

        dto.setStatusCode(rs.getInt("status_code"));

        return dto;
    }

    private String formatJsonValue(String val) {
        if (val == null) {
            return null;
        }
        String trimmed = val.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (isValidJson(trimmed)) {
            return trimmed;
        }
        // Plain text or truncated/malformed JSON: wrap safely as a valid quoted JSON string
        try {
            return objectMapper.writeValueAsString(trimmed);
        } catch (Exception e) {
            return "\"" + trimmed.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r") + "\"";
        }
    }

    private boolean isValidJson(String candidate) {
        char first = candidate.charAt(0);
        boolean looksLikeJson = (first == '{' && candidate.endsWith("}"))
                || (first == '[' && candidate.endsWith("]"))
                || (first == '"' && candidate.endsWith("\""))
                || "true".equals(candidate)
                || "false".equals(candidate)
                || "null".equals(candidate)
                || candidate.matches("^-?\\d+(\\.\\d+)?$");
        if (!looksLikeJson) {
            return false;
        }
        try {
            objectMapper.readTree(candidate);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}

