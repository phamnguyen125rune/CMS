package IVS.CMS.services.dto.response;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class ResProjectCategoryDTO {
    private Long categoryId;
    private String categoryName;
    private String slug;
    private String description;
    private Integer displayOrder;
    private Boolean isActive;
    private Long projectCount;
    private LocalDateTime createdAt;
    private Long createdBy;
    private LocalDateTime updatedAt;
    private Long updatedBy;
}
