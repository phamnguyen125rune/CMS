package IVS.CMS.services.dto.request;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReqPostStatusDTO {
    @NotEmpty(message = "Danh sách ID bài viết không được để trống")
    @Size(max = 100, message = "Chỉ được thao tác tối đa 100 bài viết mỗi lần")
    private List<@NotNull(message = "ID bài viết không hợp lệ") Long> ids;

    @NotBlank(message = "Trạng thái bài viết không được để trống")
    private String status;

    private String withdrawReason;
}
