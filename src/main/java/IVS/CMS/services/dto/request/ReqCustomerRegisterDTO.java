package IVS.CMS.services.dto.request;

import java.time.LocalDate;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReqCustomerRegisterDTO {
    @NotBlank(message = "Họ và tên không được để trống")
    @Size(max = 60, message = "Họ và tên tối đa 60 ký tự")
    private String fullName;

    @NotBlank(message = "Email không được để trống")
    @Email(message = "Email không đúng định dạng")
    @Size(max = 100, message = "Email tối đa 100 ký tự")
    private String email;

    @NotBlank(message = "Mật khẩu không được để trống")
    private String password;

    private LocalDate dateOfBirth;

    @Size(max = 15, message = "Số điện thoại tối đa 15 ký tự")
    private String phoneNumber;
}
