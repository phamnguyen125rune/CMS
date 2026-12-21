package IVS.CMS.repositories;

import IVS.CMS.domain.PostReview;
import IVS.CMS.services.dto.response.ResPostReviewDTO;

import java.util.List;

public interface PostReviewRepository {
    PostReview save(PostReview postReview);

    List<ResPostReviewDTO> findDTOByPostId(long postId);
}