package IVS.CMS.services.dto.response;

import java.time.LocalDateTime;

import IVS.CMS.domain.constants.PostStatusEnum;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResPostListDTO {
    private Long id;
    private String title;
    private String slug;
    private String summary;
    private PostStatusEnum status;
    private String withdrawReason;
    private ResPostDTO.CategoryInfo category;
    private ResPostDTO.AuthorInfo author;
    private ResPostDTO.AuthorInfo approvedBy;
    private ResPostDTO.AuthorInfo updatedBy;
    private String featuredMedia;
    private ResPostReviewDTO latestReview;

    private LocalDateTime publishedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}