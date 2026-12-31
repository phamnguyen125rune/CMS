package IVS.CMS.services.impl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import IVS.CMS.audit.events.AuditLogEvent;
import IVS.CMS.domain.PostReview;
import IVS.CMS.domain.Post;
import IVS.CMS.domain.constants.PostReviewActionEnum;
import IVS.CMS.domain.constants.PostStatusEnum;
import IVS.CMS.services.dto.request.ReqPostReviewDTO;
import IVS.CMS.services.dto.response.ResPostReviewDTO;
import IVS.CMS.repositories.PostRepository;
import IVS.CMS.repositories.PostReviewRepository;
import IVS.CMS.security.PermissionService;
import IVS.CMS.security.SecurityService;
import IVS.CMS.services.PostReviewService;
import IVS.CMS.services.error.BadRequestException;
import IVS.CMS.services.error.ForbiddenException;
import IVS.CMS.services.error.ResourceNotFoundException;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PostReviewServiceImpl implements PostReviewService {

    private final PostReviewRepository postReviewRepository;
    private final PostRepository postRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final PermissionService permissionService;

    @Override
    @Transactional
    public List<PostReview> reviewPosts(ReqPostReviewDTO req) {
        Long currentUserId = SecurityService.getCurrentUserId().orElse(null);
        if (currentUserId == null) {
            throw new ForbiddenException("Không xác định được người dùng kiểm duyệt.");
        }
        if (req.getAction() == null) {
            throw new BadRequestException("Hành động kiểm duyệt không hợp lệ.");
        }

        List<Long> uniqueIds = req.getIds() == null ? List.of() : req.getIds().stream()
                .filter(id -> id != null && id > 0)
                .distinct()
                .toList();
        if (uniqueIds.isEmpty()) {
            throw new BadRequestException("Danh sách ID bài viết không hợp lệ.");
        }
        if (uniqueIds.size() > 100) {
            throw new BadRequestException("Chỉ được thao tác tối đa 100 bài viết mỗi lần.");
        }

        List<Post> posts = postRepository.findByIds(uniqueIds);
        if (posts.size() != uniqueIds.size()) {
            throw new ResourceNotFoundException("Không tìm thấy một hoặc nhiều bài viết đã chọn.");
        }

        String newStatus;
        if (req.getAction() == PostReviewActionEnum.APPROVED) {
            for (Post post : posts) {
                if (post.getStatus() != PostStatusEnum.PENDING) {
                    throw new BadRequestException("Chỉ bài viết đang chờ duyệt mới được duyệt.");
                }
            }
            if (req.isPublishImmediately()) {
                if (!permissionService.hasPermission("post", "UPDATE")) {
                    throw new ForbiddenException("Bạn không có quyền xuất bản bài viết.");
                }
                newStatus = PostStatusEnum.PUBLISHED.name();
            } else {
                newStatus = PostStatusEnum.APPROVED.name();
            }
        } else if (req.getAction() == PostReviewActionEnum.REJECTED) {
            if (req.getComment() == null || req.getComment().trim().isEmpty()) {
                throw new BadRequestException("Vui lòng nhập lý do từ chối.");
            }
            for (Post post : posts) {
                if (post.getStatus() != PostStatusEnum.PENDING && post.getStatus() != PostStatusEnum.APPROVED) {
                    throw new BadRequestException(
                            "Chỉ bài viết đang chờ duyệt hoặc đã duyệt nhưng chưa xuất bản mới được từ chối.");
                }
            }
            newStatus = PostStatusEnum.REJECTED.name();
        } else {
            throw new BadRequestException("Hành động kiểm duyệt chỉ được là APPROVED hoặc REJECTED.");
        }

        int affectedRows = postRepository.updateStatusByIds(uniqueIds, newStatus, null);
        if (affectedRows != uniqueIds.size()) {
            throw new BadRequestException("Không thể cập nhật trạng thái kiểm duyệt cho một hoặc nhiều bài viết.");
        }

        LocalDateTime now = LocalDateTime.now();
        List<PostReview> savedReviews = posts.stream().map(post -> {
            PostReview review = new PostReview();
            review.setPostId(post.getPostId());
            review.setReviewerId(currentUserId);
            review.setAction(req.getAction());
            review.setComment(req.getComment());
            review.setCreatedAt(now);
            return review;
        }).toList();
        postReviewRepository.saveAll(savedReviews);

        for (PostReview savedReview : savedReviews) {
            long postId = savedReview.getPostId();
            this.eventPublisher.publishEvent(new AuditLogEvent(
                    currentUserId,
                    "POST_REVIEW",
                    postId,
                    "REVIEW_" + req.getAction().name(),
                    req,
                    savedReview,
                    200));

            if (PostStatusEnum.PUBLISHED.name().equals(newStatus)) {
                this.eventPublisher.publishEvent(new AuditLogEvent(
                        currentUserId,
                        "POST",
                        postId,
                        "PUBLISH",
                        Map.of("publishImmediately", true),
                        Map.of("postId", postId, "newStatus", PostStatusEnum.PUBLISHED.name()),
                        200));
            }
        }

        return savedReviews;
    }

    @Override
    public List<ResPostReviewDTO> getReviewsByPostId(long postId) {
        postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Bài viết không tồn tại"));
        return postReviewRepository.findDTOByPostId(postId);
    }

}