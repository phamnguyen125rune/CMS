package IVS.CMS.services.dto.request;

import IVS.CMS.domain.constants.PostStatusEnum;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
public class ReqPostCreateDTO {
    @NotBlank(message = "Tiêu đề không được để trống")
    @Size(max = 100, message = "Tiêu đề tối đa 100 ký tự")
    private String title;
    @NotBlank(message = "Slug (đường dẫn) không được để trống")
    @Size(max = 255, message = "Slug tối đa 255 ký tự")
    private String slug;
    private String summary;
    @NotBlank(message = "Nội dung bài viết không được để trống")
    private String content;

    @Size(max = 255, message = "Meta title tối đa 255 ký tự")
    private String metaTitle;
    @Size(max = 320, message = "Meta description tối đa 320 ký tự")
    private String metaDescription;
    @Size(max = 255, message = "Canonical URL tối đa 255 ký tự")
    private String canonicalUrl;
    private Boolean isIndexable = true;
    private Boolean isFollowable = true;

    @Size(max = 255, message = "OG title tối đa 255 ký tự")
    private String ogTitle;
    @Size(max = 320, message = "OG description tối đa 320 ký tự")
    private String ogDescription;
    private Long ogImageId;
    private Long featuredMediaId;

    @NotNull(message = "Danh mục bài viết không được để trống")
    private Long categoryId;
    private LocalDateTime publishedAt;

    private List<Long> tagIds;
    private List<Long> mediaIds;
    private Boolean allowComments = true;
    private PostStatusEnum status = PostStatusEnum.DRAFT;
}