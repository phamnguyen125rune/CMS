package IVS.CMS.controllers;

import IVS.CMS.domain.PostReview;
import IVS.CMS.services.dto.request.ReqPostReviewDTO;
import IVS.CMS.services.dto.response.ResPostReviewDTO;
import IVS.CMS.services.PostReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/posts/{postId}/reviews")
@RequiredArgsConstructor
public class PostReviewController {

    private final PostReviewService postReviewService;

    @PostMapping
    @PreAuthorize("@permissionService.hasPermission('post-review', 'VIEW') and @permissionService.hasPermission('post-review', 'CREATE')")
    public ResponseEntity<PostReview> reviewPost(
            @PathVariable("postId") long postId,
            @Valid @RequestBody ReqPostReviewDTO req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(this.postReviewService.reviewPost(postId, req));
    }

    @GetMapping
    @PreAuthorize("@permissionService.hasPermission('post-review', 'VIEW')")
    public ResponseEntity<List<ResPostReviewDTO>> getPostReviews(@PathVariable("postId") long postId) {
        return ResponseEntity.ok(this.postReviewService.getReviewsByPostId(postId));
    }

}