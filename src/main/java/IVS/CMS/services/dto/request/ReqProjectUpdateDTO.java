package IVS.CMS.services.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReqProjectUpdateDTO {
    @NotBlank(message = "Tiêu đề dự án không được để trống")
    @Size(max = 200, message = "Tiêu đề dự án không vượt quá 200 ký tự")
    private String title;

    @Size(max = 255, message = "Slug không vượt quá 255 ký tự")
    private String slug;

    @Size(max = 200, message = "Tên khách hàng không vượt quá 200 ký tự")
    private String clientName;

    private Long categoryId;

    @Size(max = 100, message = "Lĩnh vực không vượt quá 100 ký tự")
    private String category;

    @Size(max = 20, message = "Năm thực hiện không vượt quá 20 ký tự")
    private String year;

    @Size(max = 1000, message = "Đường dẫn ảnh đại diện không vượt quá 1000 ký tự")
    private String heroImageUrl;

    private String summary;
    private String contentJson;

    private Boolean isFeatured;
    private Integer displayOrder;
    private Boolean isActive;
}
