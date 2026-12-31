package IVS.CMS.services;

import IVS.CMS.domain.PostReview;
import IVS.CMS.services.dto.request.ReqPostReviewDTO;
import IVS.CMS.services.dto.response.ResPostReviewDTO;

import java.util.List;

public interface PostReviewService {
    List<PostReview> reviewPosts(ReqPostReviewDTO req);

    List<ResPostReviewDTO> getReviewsByPostId(long postId);
}