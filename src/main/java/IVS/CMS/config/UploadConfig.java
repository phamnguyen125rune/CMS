package IVS.CMS.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Cấu hình giới hạn dung lượng upload file (application.properties: cms.upload.*).
 * Áp dụng tại FileUploadServiceImpl và MediaServiceImpl.
 */
@Configuration
@ConfigurationProperties(prefix = "cms.upload")
public class UploadConfig {

    private long avatarMaxFileSizeBytes = 10L * 1024 * 1024;
    private long mediaMaxFileSizeBytes = 10L * 1024 * 1024;

    public long getAvatarMaxFileSizeBytes() {
        return avatarMaxFileSizeBytes;
    }

    public void setAvatarMaxFileSizeBytes(long avatarMaxFileSizeBytes) {
        this.avatarMaxFileSizeBytes = avatarMaxFileSizeBytes;
    }

    public long getMediaMaxFileSizeBytes() {
        return mediaMaxFileSizeBytes;
    }

    public void setMediaMaxFileSizeBytes(long mediaMaxFileSizeBytes) {
        this.mediaMaxFileSizeBytes = mediaMaxFileSizeBytes;
    }
}
