package IVS.CMS.services.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

public class ReqIdsDTO {
    @NotEmpty(message = "Danh sách ID không được để trống")
    @Size(max = 100, message = "Tối đa 100 mục mỗi lần xử lý")
    private List<@NotNull @Positive Long> ids;

    public List<Long> getIds() {
        return ids;
    }

    public void setIds(List<Long> ids) {
        this.ids = ids;
    }
}
