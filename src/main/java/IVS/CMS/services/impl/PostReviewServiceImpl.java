package IVS.CMS.services.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import IVS.CMS.domain.PostReview;
import IVS.CMS.domain.Post;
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
    private final org.springframework.context.ApplicationEventPublisher eventPublisher;
    private final PermissionService permissionService;

    @Override
    @Transactional
    public PostReview reviewPost(long postId, ReqPostReviewDTO req) {
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Bài viết không tồn tại"));

        Long currentUserId = SecurityService.getCurrentUserId().orElse(null);
        if (currentUserId == null) {
            throw new ForbiddenException("Không xác định được người dùng kiểm duyệt.");
        }
        if (req.getAction() == null) {
            throw new BadRequestException("Hành động kiểm duyệt không hợp lệ.");
        }

        String newStatus;
        if (req.getAction() == IVS.CMS.domain.constants.PostReviewActionEnum.APPROVED) {
            if (post.getStatus() != PostStatusEnum.PENDING) {
                throw new BadRequestException("Chỉ bài viết đang chờ duyệt mới được duyệt.");
            }
            if (req.isPublishImmediately()) {
                if (!permissionService.hasPermission("post", "UPDATE")) {
                    throw new ForbiddenException("Bạn không có quyền xuất bản bài viết.");
                }
                newStatus = PostStatusEnum.PUBLISHED.name();
            } else {
                newStatus = PostStatusEnum.APPROVED.name();
            }
        } else if (req.getAction() == IVS.CMS.domain.constants.PostReviewActionEnum.REJECTED) {
            if (req.getComment() == null || req.getComment().trim().isEmpty()) {
                throw new BadRequestException("Vui lòng nhập lý do từ chối.");
            }
            if (post.getStatus() != PostStatusEnum.PENDING && post.getStatus() != PostStatusEnum.APPROVED) {
                throw new BadRequestException(
                        "Chỉ bài viết đang chờ duyệt hoặc đã duyệt nhưng chưa xuất bản mới được từ chối.");
            }
            newStatus = PostStatusEnum.REJECTED.name();
        } else {
            throw new BadRequestException("Hành động kiểm duyệt chỉ được là APPROVED hoặc REJECTED.");
        }

        PostReview review = new PostReview();
        review.setPostId(postId);
        review.setReviewerId(currentUserId);
        review.setAction(req.getAction());
        review.setComment(req.getComment());
        review.setCreatedAt(LocalDateTime.now());

        PostReview savedReview = postReviewRepository.save(review);

        postRepository.updateStatus(postId, newStatus, null);
        post.setStatus(PostStatusEnum.valueOf(newStatus));

        this.eventPublisher.publishEvent(new IVS.CMS.audit.events.AuditLogEvent(
                currentUserId,
                "POST_REVIEW",
                postId,
                "REVIEW_" + req.getAction().name(),
                req,
                savedReview,
                200));

        if (PostStatusEnum.PUBLISHED.name().equals(newStatus)) {
            this.eventPublisher.publishEvent(new IVS.CMS.audit.events.AuditLogEvent(
                    currentUserId,
                    "POST",
                    postId,
                    "PUBLISH",
                    java.util.Map.of("publishImmediately", true),
                    java.util.Map.of("postId", postId, "newStatus", PostStatusEnum.PUBLISHED.name()),
                    200));
        }

        return savedReview;
    }

    @Override
    public List<ResPostReviewDTO> getReviewsByPostId(long postId) {
        postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Bài viết không tồn tại"));
        return postReviewRepository.findDTOByPostId(postId);
    }

}