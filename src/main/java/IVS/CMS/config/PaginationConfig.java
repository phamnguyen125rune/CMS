package IVS.CMS.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Cấu hình phân trang dùng chung (application.properties: cms.pagination.*).
 * Áp dụng tại PageQuery, Banner, FormDetail, AuditLog, Media, Project, Post,
 * User, JobApplication và Ga4Analytics.
 */
@Configuration
@ConfigurationProperties(prefix = "cms.pagination")
public class PaginationConfig {

    private int defaultPage = 1;
    private int defaultSize = 10;
    private int maxSize = 100;
    private int auditDefaultSize = 20;
    private int auditExportMaxLimit = 5000;

    public int getDefaultPage() {
        return defaultPage;
    }

    public void setDefaultPage(int defaultPage) {
        this.defaultPage = defaultPage;
    }

    public int getDefaultSize() {
        return defaultSize;
    }

    public void setDefaultSize(int defaultSize) {
        this.defaultSize = defaultSize;
    }

    public int getMaxSize() {
        return maxSize;
    }

    public void setMaxSize(int maxSize) {
        this.maxSize = maxSize;
    }

    public int getAuditDefaultSize() {
        return auditDefaultSize;
    }

    public void setAuditDefaultSize(int auditDefaultSize) {
        this.auditDefaultSize = auditDefaultSize;
    }

    public int getAuditExportMaxLimit() {
        return auditExportMaxLimit;
    }

    public void setAuditExportMaxLimit(int auditExportMaxLimit) {
        this.auditExportMaxLimit = auditExportMaxLimit;
    }
}
