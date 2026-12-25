package IVS.CMS.domain;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class Project {
    private Long projectId;
    private String title;
    private String slug;
    private String clientName;
    private Long categoryId;
    private String category;
    private String year;
    private String heroImageUrl;
    private String summary;
    private String contentJson;
    private Boolean isFeatured;
    private Integer displayOrder;
    private Boolean isActive;
    private LocalDateTime createdAt;
    private Long createdBy;
    private LocalDateTime updatedAt;
    private Long updatedBy;
}
