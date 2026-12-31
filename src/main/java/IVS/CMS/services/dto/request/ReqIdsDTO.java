package IVS.CMS.services.dto.request;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReqIdsDTO {
    @NotEmpty(message = "Danh sách ID không được để trống")
    @Size(max = 100, message = "Chỉ được thao tác tối đa 100 mục mỗi lần")
    private List<@NotNull(message = "ID không được để trống") @Positive(message = "ID phải là số nguyên dương") Long> ids;
}
