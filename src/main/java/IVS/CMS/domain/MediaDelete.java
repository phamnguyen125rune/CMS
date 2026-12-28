package IVS.CMS.domain;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MediaDelete {

    private long deleteId;

    private long mediaId;

    private String uploadFile;

    private String resourceType;

    private String status = "PENDING";

    private int retryCount;

    private String errorMessage;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private LocalDateTime completedAt;
}