package IVS.CMS.services.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReqChangeEmailVerifyDTO {
    @NotBlank(message = "Email mới không được để trống")
    @Email(message = "Email mới không đúng định dạng")
    private String newEmail;

    @NotBlank(message = "Mã xác thực không được để trống")
    private String otp;
}
