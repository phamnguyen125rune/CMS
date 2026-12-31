package IVS.CMS.audit.events;

import java.time.LocalDateTime;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import IVS.CMS.repositories.AuditLogRepository;
import IVS.CMS.audit.utils.AuditDataSanitizer;
import IVS.CMS.domain.AuditLog;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Lắng nghe AuditLogEvent và ghi log vào cơ sở dữ liệu ở luồng ngầm.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuditLogEventListener {

    private final AuditLogRepository auditLogRepository;
    private final AuditDataSanitizer sanitizer;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onAuditLogEvent(AuditLogEvent event) {
        try {
            AuditLog logEntity = new AuditLog();
            logEntity.setUserId(event.getUserId());
            logEntity.setDeviceId(event.getDeviceId());
            logEntity.setIpAddress(event.getIpAddress());
            logEntity.setUserAgent(event.getUserAgent());
            logEntity.setEntityType(event.getEntityType() != null ? event.getEntityType() : "UNKNOWN");
            logEntity.setEntityId(event.getEntityId() != null ? event.getEntityId().intValue() : 0);
            logEntity.setAction(event.getAction() != null ? event.getAction() : "UNKNOWN");

            logEntity.setOldValue(sanitizer.sanitizeAndSerialize(event.getRequestData()));
            logEntity.setNewValue(sanitizer.sanitizeAndSerialize(event.getResponseData()));

            logEntity.setStatusCode(event.getStatusCode() != null ? event.getStatusCode() : 200);
            logEntity.setCreatedAt(LocalDateTime.now());

            auditLogRepository.save(logEntity);
        } catch (Exception e) {
            log.error(e.getMessage(), e);
        }
    }
}
