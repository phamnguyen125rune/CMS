package IVS.CMS.services.impl;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

import IVS.CMS.config.PaginationConfig;
import IVS.CMS.domain.PageQuery;
import IVS.CMS.services.dto.request.ReqAuditLogFilterDTO;
import IVS.CMS.services.dto.response.ResAuditLogDTO;
import IVS.CMS.services.dto.response.ResAuditLogSearchDTO;
import IVS.CMS.services.dto.response.ResultPaginationDTO;
import IVS.CMS.repositories.AuditLogRepository;
import IVS.CMS.services.AuditLogService;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuditLogServiceImpl implements AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final PaginationConfig paginationConfig;
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public ResAuditLogSearchDTO searchAuditLogs(ReqAuditLogFilterDTO filter, long requestStartTime) {
        if (filter == null) {
            filter = new ReqAuditLogFilterDTO();
        }

        PageQuery pagination = PageQuery.of(filter.getPage(), filter.getSize(),
                this.paginationConfig.getAuditDefaultSize(), this.paginationConfig);

        ResAuditLogSearchDTO.SummaryStats summary = this.auditLogRepository.aggregateMetrics(filter);
        List<ResAuditLogDTO> items = this.auditLogRepository.findAll(filter, pagination.size(), pagination.offset());

        long executionTimeMs = System.currentTimeMillis() - requestStartTime;
        if (summary != null) {
            summary.setExecutionTimeMs(executionTimeMs);
        }

        long total = (summary != null) ? summary.getTotalRecords() : 0L;

        ResultPaginationDTO.Meta meta = new ResultPaginationDTO.Meta();
        meta.setPage(pagination.page());
        meta.setPageSize(pagination.size());
        meta.setPages(pagination.totalPages(total));
        meta.setTotal(total);

        return ResAuditLogSearchDTO.builder()
                .summary(summary)
                .meta(meta)
                .items(items)
                .build();
    }

    @Override
    public ResultPaginationDTO getAllAuditLogs(ReqAuditLogFilterDTO filter, int page, int pageSize) {
        PageQuery pagination = PageQuery.of(page, pageSize, this.paginationConfig);

        long total = this.auditLogRepository.count(filter);
        List<ResAuditLogDTO> listAuditLogRes = this.auditLogRepository.findAll(filter, pagination.size(),
                pagination.offset());

        ResultPaginationDTO.Meta meta = new ResultPaginationDTO.Meta();
        meta.setPage(pagination.page());
        meta.setPageSize(pagination.size());
        meta.setPages(pagination.totalPages(total));
        meta.setTotal(total);

        ResultPaginationDTO res = new ResultPaginationDTO();
        res.setMeta(meta);
        res.setResult(listAuditLogRes);

        return res;
    }

    @Override
    public byte[] exportToCsv(ReqAuditLogFilterDTO filter, int limit) {
        int maxLimit = this.paginationConfig.getAuditExportMaxLimit();
        int resolvedLimit = (limit >= 1) ? Math.min(limit, maxLimit) : maxLimit;
        List<ResAuditLogDTO> logs = this.auditLogRepository.findForExport(filter, resolvedLimit);

        StringBuilder sb = new StringBuilder();
        // UTF-8 BOM Excel Vietnamese display support
        sb.append('\uFEFF');
        sb.append("Log ID,Thời gian,Mã User,Device ID,IP,Thực thể,ID Thực thể,Hành động,Mã HTTP\n");

        for (ResAuditLogDTO item : logs) {
            sb.append(escapeCsv(item.getLogId())).append(",");
            sb.append(escapeCsv(item.getCreatedAt() != null ? item.getCreatedAt().format(DATE_TIME_FORMATTER) : "")).append(",");
            sb.append(escapeCsv(item.getUserId())).append(",");
            sb.append(escapeCsv(item.getDeviceId())).append(",");
            sb.append(escapeCsv(item.getIpAddress())).append(",");
            sb.append(escapeCsv(item.getEntityType())).append(",");
            sb.append(escapeCsv(item.getEntityId())).append(",");
            sb.append(escapeCsv(item.getAction())).append(",");
            sb.append(escapeCsv(item.getStatusCode())).append("\n");
        }

        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String escapeCsv(Object value) {
        if (value == null) {
            return "\"\"";
        }
        String str = String.valueOf(value);
        // Prevent CSV formula injection in spreadsheet tools
        if (!str.isEmpty()) {
            char first = str.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                str = "'" + str;
            }
        }
        str = str.replace("\"", "\"\"");
        return "\"" + str + "\"";
    }
}
