package IVS.CMS.services.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReqUserBulkStatusDTO extends ReqIdsDTO {
    @NotBlank(message = "Trạng thái không được trống")
    @Pattern(regexp = "(?i)^(ACTIVE|LOCKED)$", message = "Trạng thái không hợp lệ. Chỉ nhận ACTIVE hoặc LOCKED")
    private String status;
}
