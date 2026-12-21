package IVS.CMS.services.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReqUpdateAboutPageDTO {

    @NotBlank(message = "Nội dung trang Giới thiệu không được để trống")
    private String contentJson;
}
