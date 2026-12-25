package IVS.CMS.services.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReqProjectCategoryDTO {
    @NotBlank(message = "Tên lĩnh vực không được để trống")
    @Size(max = 100, message = "Tên lĩnh vực tối đa 100 ký tự")
    private String categoryName;

    @Size(max = 150, message = "Slug tối đa 150 ký tự")
    private String slug;

    @Size(max = 500, message = "Mô tả tối đa 500 ký tự")
    private String description;

    private Integer displayOrder;

    private Boolean isActive;
}
