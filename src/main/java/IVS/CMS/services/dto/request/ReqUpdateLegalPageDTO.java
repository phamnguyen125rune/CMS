package IVS.CMS.services.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReqUpdateLegalPageDTO {
    @NotBlank(message = "Nội dung trang pháp lý không được để trống")
    private String contentJson;
}
