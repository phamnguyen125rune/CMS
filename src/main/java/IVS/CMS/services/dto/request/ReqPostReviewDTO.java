package IVS.CMS.services.dto.request;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import IVS.CMS.domain.constants.PostReviewActionEnum;

@Getter
@Setter
public class ReqPostReviewDTO {
    @NotEmpty(message = "Danh sách ID bài viết không được để trống")
    @Size(max = 100, message = "Chỉ được thao tác tối đa 100 bài viết mỗi lần")
    private List<@NotNull(message = "ID bài viết không hợp lệ") Long> ids;

    @NotNull(message = "Hành động duyệt không được để trống")
    private PostReviewActionEnum action;

    private String comment;

    private boolean publishImmediately;
}
