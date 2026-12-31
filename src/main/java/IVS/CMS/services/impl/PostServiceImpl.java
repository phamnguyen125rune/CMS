package IVS.CMS.services.impl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import IVS.CMS.config.PaginationConfig;
import IVS.CMS.domain.PageQuery;
import IVS.CMS.domain.PostCategory;
import IVS.CMS.domain.Post;
import IVS.CMS.domain.PostReview;
import IVS.CMS.domain.User;
import IVS.CMS.domain.constants.PostReviewActionEnum;
import IVS.CMS.domain.constants.PostStatusEnum;
import IVS.CMS.services.dto.request.ReqPostCreateDTO;
import IVS.CMS.services.dto.request.ReqPostFilterDTO;
import IVS.CMS.services.dto.request.ReqPostStatusDTO;
import IVS.CMS.services.dto.request.ReqPostUpdateDTO;
import IVS.CMS.services.dto.response.ResPostDTO;
import IVS.CMS.services.dto.response.ResPostListDTO;
import IVS.CMS.services.dto.response.ResultPaginationDTO;
import IVS.CMS.repositories.PostCategoryRepository;
import IVS.CMS.repositories.PostRepository;
import IVS.CMS.repositories.PostReviewRepository;
import IVS.CMS.repositories.UserRepository;
import IVS.CMS.security.PermissionService;
import IVS.CMS.security.SecurityService;
import IVS.CMS.services.PostService;
import IVS.CMS.services.mapper.PostMapper;
import IVS.CMS.services.error.BadRequestException;
import IVS.CMS.services.error.ResourceNotFoundException;
import IVS.CMS.audit.events.AuditLogEvent;
import org.springframework.context.ApplicationEventPublisher;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PostServiceImpl implements PostService {

    private final PostRepository postRepository;
    private final PostReviewRepository postReviewRepository;
    private final PostCategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final PostMapper postMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final PermissionService permissionService;
    private final PaginationConfig paginationConfig;

    @Override
    @Transactional
    public ResPostDTO createPost(ReqPostCreateDTO req) {
        if (this.postRepository.existsBySlug(req.getSlug())) {
            throw new BadRequestException("Đường dẫn (slug) '" + req.getSlug() + "' đã tồn tại");
        }
        PostCategory category = this.categoryRepository.findById(req.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Danh mục không tồn tại"));

        PostStatusEnum initialStatus = req.getStatus() != null ? req.getStatus() : PostStatusEnum.DRAFT;
        if (initialStatus != PostStatusEnum.DRAFT && initialStatus != PostStatusEnum.PENDING) {
            throw new BadRequestException("Chỉ được tạo bài viết ở trạng thái DRAFT hoặc PENDING.");
        }

        Post post = this.postMapper.reqCreateToPost(req);
        post.setStatus(initialStatus);
        post.setCreatedAt(LocalDateTime.now());
        post.setCreatedBy(SecurityService.getCurrentUserId().orElse(null));

        Post savedPost = this.postRepository.save(post);
        if (initialStatus == PostStatusEnum.PENDING) {
            PostReview pendingReview = new PostReview();
            pendingReview.setPostId(savedPost.getPostId());
            pendingReview.setReviewerId(savedPost.getCreatedBy());
            pendingReview.setAction(PostReviewActionEnum.PENDING);
            pendingReview.setCreatedAt(LocalDateTime.now());
            this.postReviewRepository.save(pendingReview);
        }
        this.postRepository.addTagsToPost(savedPost.getPostId(), req.getTagIds());
        this.postRepository.addMediaToPost(savedPost.getPostId(), req.getMediaIds());

        String authorName = getAuthorName(savedPost.getCreatedBy());
        String ogImageUrl = getOgImageUrl(savedPost);

        ResPostDTO resDTO = this.postMapper.postToResPostDTO(savedPost, category, authorName, ogImageUrl);
        resDTO.setTags(this.postRepository.getTagsByPostId(savedPost.getPostId()));
        resDTO.setMediaList(this.postRepository.getMediaByPostId(savedPost.getPostId()));
        populateReviews(resDTO, savedPost.getPostId());

        Long currentUserId = SecurityService.getCurrentUserId().orElse(savedPost.getCreatedBy());
        this.eventPublisher.publishEvent(new AuditLogEvent(
                currentUserId,
                "POST",
                savedPost.getPostId(),
                "CREATE",
                req,
                resDTO,
                201
        ));

        return resDTO;
    }

    @Override
    @Transactional
    public ResPostDTO updatePost(long id, ReqPostUpdateDTO req) {
        Post currentPost = this.postRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Bài viết không tồn tại"));

        if (currentPost.getStatus() != PostStatusEnum.DRAFT
                && currentPost.getStatus() != PostStatusEnum.REJECTED
                && currentPost.getStatus() != PostStatusEnum.UNPUBLISHED
                && currentPost.getStatus() != PostStatusEnum.APPROVED) {
            throw new BadRequestException(
                    "Chỉ bài viết ở trạng thái DRAFT, REJECTED, UNPUBLISHED hoặc APPROVED mới được chỉnh sửa.");
        }

        if (this.postRepository.existsBySlugForUpdate(id, req.getSlug())) {
            throw new BadRequestException("Đường dẫn (slug) '" + req.getSlug() + "' đã tồn tại");
        }

        PostCategory category = this.categoryRepository.findById(req.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Danh mục không tồn tại"));

        Post tempPost = this.postMapper.reqUpdateToPost(req);
        currentPost.setTitle(tempPost.getTitle());
        currentPost.setSlug(tempPost.getSlug());
        currentPost.setSummary(tempPost.getSummary());
        currentPost.setContent(tempPost.getContent());
        currentPost.setCategoryId(tempPost.getCategoryId());
        currentPost.setMetaTitle(tempPost.getMetaTitle());
        currentPost.setMetaDescription(tempPost.getMetaDescription());
        currentPost.setCanonicalUrl(tempPost.getCanonicalUrl());
        if (tempPost.getIsIndexable() != null) {
            currentPost.setIsIndexable(tempPost.getIsIndexable());
        }
        if (tempPost.getIsFollowable() != null) {
            currentPost.setIsFollowable(tempPost.getIsFollowable());
        }
        if (tempPost.getAllowComments() != null) {
            currentPost.setAllowComments(tempPost.getAllowComments());
        }
        if (tempPost.getPublishedAt() != null) {
            currentPost.setPublishedAt(tempPost.getPublishedAt());
        }
        currentPost.setOgTitle(tempPost.getOgTitle());
        currentPost.setOgDescription(tempPost.getOgDescription());
        currentPost.setOgImageId(tempPost.getOgImageId());
        currentPost.setFeaturedMediaId(tempPost.getFeaturedMediaId());

        boolean movedApprovedToPending = currentPost.getStatus() == PostStatusEnum.APPROVED;
        if (currentPost.getStatus() == PostStatusEnum.REJECTED
                || currentPost.getStatus() == PostStatusEnum.UNPUBLISHED) {
            currentPost.setStatus(PostStatusEnum.DRAFT);
        } else if (movedApprovedToPending) {
            currentPost.setStatus(PostStatusEnum.PENDING);
        }

        currentPost.setUpdatedAt(LocalDateTime.now());
        Long editorUserId = SecurityService.getCurrentUserId().orElse(null);
        currentPost.setUpdatedBy(editorUserId);

        Post updatedPost = this.postRepository.save(currentPost);

        if (movedApprovedToPending) {
            PostReview pendingReview = new PostReview();
            pendingReview.setPostId(updatedPost.getPostId());
            pendingReview.setReviewerId(editorUserId != null ? editorUserId : updatedPost.getCreatedBy());
            pendingReview.setAction(PostReviewActionEnum.PENDING);
            pendingReview.setCreatedAt(LocalDateTime.now());
            this.postReviewRepository.save(pendingReview);
        }

        this.postRepository.removeAllTagsFromPost(id);
        this.postRepository.addTagsToPost(id, req.getTagIds());
        this.postRepository.removeAllMediaFromPost(id);
        this.postRepository.addMediaToPost(id, req.getMediaIds());

        String authorName = getAuthorName(updatedPost.getCreatedBy());
        String ogImageUrl = getOgImageUrl(updatedPost);

        ResPostDTO resDTO = this.postMapper.postToResPostDTO(updatedPost, category, authorName, ogImageUrl);
        resDTO.setTags(this.postRepository.getTagsByPostId(id));
        resDTO.setMediaList(this.postRepository.getMediaByPostId(id));
        populateReviews(resDTO, id);

        Long currentUserId = SecurityService.getCurrentUserId().orElse(null);
        this.eventPublisher.publishEvent(new AuditLogEvent(
                currentUserId,
                "POST",
                id,
                "UPDATE",
                req,
                resDTO,
                200
        ));

        return resDTO;
    }

    @Override
    public ResPostDTO getPostById(long id) {
        Post post = this.postRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Bài viết không tồn tại"));

        PostCategory category = null;
        if (post.getCategoryId() != null && post.getCategoryId() > 0) {
            category = this.categoryRepository.findById(post.getCategoryId()).orElse(null);
        }

        String authorName = getAuthorName(post.getCreatedBy());
        String ogImageUrl = getOgImageUrl(post);

        ResPostDTO resDTO = this.postMapper.postToResPostDTO(post, category, authorName, ogImageUrl);
        resDTO.setTags(this.postRepository.getTagsByPostId(id));
        resDTO.setMediaList(this.postRepository.getMediaByPostId(id));
        populateReviews(resDTO, id);

        return resDTO;
    }

    @Override
    public ResultPaginationDTO getAllPosts(ReqPostFilterDTO filter, int page, int pageSize) {
        PageQuery pagination = PageQuery.of(page, pageSize, this.paginationConfig);

        long total = this.postRepository.count(filter);
        int pages = pagination.totalPages(total);
        int offset = pagination.offset();

        List<ResPostListDTO> listPostRes = this.postRepository.findAll(filter, pagination.size(), offset);

        ResultPaginationDTO.Meta meta = new ResultPaginationDTO.Meta();
        meta.setPage(pagination.page());
        meta.setPageSize(pagination.size());
        meta.setPages(pages);
        meta.setTotal(total);

        ResultPaginationDTO res = new ResultPaginationDTO();
        res.setMeta(meta);
        res.setResult(listPostRes);

        return res;
    }

    @Override
    @Transactional(readOnly = true)
    public ResultPaginationDTO getPublicPosts(ReqPostFilterDTO filter, int page, int pageSize) {
        ReqPostFilterDTO publicFilter = filter == null ? new ReqPostFilterDTO() : filter;
        publicFilter.setStatus(PostStatusEnum.PUBLISHED.name());
        return getAllPosts(publicFilter, page, pageSize);
    }

    @Override
    @Transactional
    public void deletePosts(List<Long> ids) {
        List<Long> uniqueIds = normalizeUniqueIds(ids);
        List<Post> posts = loadPostsByIds(uniqueIds);

        for (Post post : posts) {
            if (post.getStatus() != PostStatusEnum.DRAFT
                    && post.getStatus() != PostStatusEnum.REJECTED
                    && post.getStatus() != PostStatusEnum.UNPUBLISHED) {
                throw new BadRequestException(
                        "Chỉ bài viết ở trạng thái DRAFT, REJECTED hoặc UNPUBLISHED mới được xóa.");
            }
        }

        int affectedRows = this.postRepository.updateStatusByIds(uniqueIds, PostStatusEnum.DELETED.name(), null);
        if (affectedRows != uniqueIds.size()) {
            throw new BadRequestException("Không thể xóa một hoặc nhiều bài viết đã chọn.");
        }

        Long currentUserId = SecurityService.getCurrentUserId().orElse(null);
        for (Post post : posts) {
            this.eventPublisher.publishEvent(new AuditLogEvent(
                    currentUserId,
                    "POST",
                    post.getPostId(),
                    "DELETE",
                    java.util.Map.of("postId", post.getPostId(), "title", post.getTitle() != null ? post.getTitle() : ""),
                    java.util.Map.of("postId", post.getPostId(), "message", "Xóa bài viết thành công"),
                    200
            ));
        }
    }

    @Override
    @Transactional
    public void changeStatuses(ReqPostStatusDTO req) {
        String status = req != null ? req.getStatus() : null;
        String withdrawReason = req != null ? req.getWithdrawReason() : null;

        PostStatusEnum newStatus;
        try {
            newStatus = PostStatusEnum.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new BadRequestException("Trạng thái bài viết không hợp lệ.");
        }

        List<Long> uniqueIds = normalizeUniqueIds(req != null ? req.getIds() : null);
        List<Post> posts = loadPostsByIds(uniqueIds);

        if (newStatus == PostStatusEnum.PUBLISHED || newStatus == PostStatusEnum.UNPUBLISHED) {
            requirePublishingPermission();
        } else if (newStatus == PostStatusEnum.DRAFT) {
            if (withdrawReason == null || withdrawReason.trim().isEmpty()) {
                throw new BadRequestException("Lý do rút bài viết không được để trống.");
            }
            withdrawReason = withdrawReason.trim();
        } else if (newStatus != PostStatusEnum.PENDING) {
            throw new BadRequestException(
                    "Chỉ được chuyển bài viết sang DRAFT, PENDING, PUBLISHED hoặc UNPUBLISHED qua API này.");
        }

        for (Post post : posts) {
            PostStatusEnum oldStatus = post.getStatus();
            if (newStatus == PostStatusEnum.PENDING) {
                if (oldStatus != PostStatusEnum.DRAFT
                        && oldStatus != PostStatusEnum.REJECTED
                        && oldStatus != PostStatusEnum.UNPUBLISHED) {
                    throw new BadRequestException(
                            "Chỉ bài viết ở trạng thái DRAFT, REJECTED hoặc UNPUBLISHED mới được gửi duyệt.");
                }
            } else if (newStatus == PostStatusEnum.DRAFT) {
                if (oldStatus != PostStatusEnum.PENDING && oldStatus != PostStatusEnum.APPROVED) {
                    throw new BadRequestException("Chỉ bài viết đang chờ duyệt hoặc đã duyệt mới có thể rút về DRAFT.");
                }
            } else if (newStatus == PostStatusEnum.PUBLISHED) {
                if (oldStatus != PostStatusEnum.APPROVED) {
                    throw new BadRequestException("Chỉ bài viết đã được duyệt mới được xuất bản.");
                }
            } else if (newStatus == PostStatusEnum.UNPUBLISHED) {
                if (oldStatus != PostStatusEnum.PUBLISHED) {
                    throw new BadRequestException("Chỉ bài viết đang xuất bản mới được ngừng xuất bản.");
                }
            }
        }

        Long updatedBy = SecurityService.getCurrentUserId().orElse(null);
        String effectiveWithdrawReason = newStatus == PostStatusEnum.DRAFT ? withdrawReason : null;
        int affectedRows = this.postRepository.updateStatusByIds(uniqueIds, newStatus.name(), effectiveWithdrawReason);
        if (affectedRows != uniqueIds.size()) {
            throw new BadRequestException("Không thể cập nhật trạng thái một hoặc nhiều bài viết đã chọn.");
        }

        LocalDateTime now = LocalDateTime.now();
        if (newStatus == PostStatusEnum.PENDING) {
            List<PostReview> pendingReviews = posts.stream().map(post -> {
                PostReview pendingReview = new PostReview();
                pendingReview.setPostId(post.getPostId());
                pendingReview.setReviewerId(updatedBy);
                pendingReview.setAction(PostReviewActionEnum.PENDING);
                pendingReview.setCreatedAt(now);
                return pendingReview;
            }).toList();
            this.postReviewRepository.saveAll(pendingReviews);
        }
        for (Post post : posts) {
            PostStatusEnum oldStatus = post.getStatus();
            this.eventPublisher.publishEvent(new AuditLogEvent(
                    updatedBy,
                    "POST",
                    post.getPostId(),
                    "UPDATE_STATUS",
                    java.util.Map.of("status", status),
                    java.util.Map.of(
                            "postId", post.getPostId(),
                            "oldStatus", oldStatus != null ? oldStatus.name() : "N/A",
                            "newStatus", newStatus.name(),
                            "withdrawReason", effectiveWithdrawReason != null ? effectiveWithdrawReason : "",
                            "message", "Cập nhật trạng thái bài viết thành công"
                    ),
                    200
            ));
        }
    }

    private List<Long> normalizeUniqueIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new BadRequestException("Danh sách ID bài viết không được để trống.");
        }
        List<Long> uniqueIds = ids.stream()
                .filter(id -> id != null && id > 0)
                .distinct()
                .toList();
        if (uniqueIds.isEmpty()) {
            throw new BadRequestException("Danh sách ID bài viết không hợp lệ.");
        }
        if (uniqueIds.size() > 100) {
            throw new BadRequestException("Chỉ được thao tác tối đa 100 bài viết mỗi lần.");
        }
        return uniqueIds;
    }

    private List<Post> loadPostsByIds(List<Long> uniqueIds) {
        List<Post> posts = this.postRepository.findByIds(uniqueIds);
        if (posts.size() != uniqueIds.size()) {
            throw new ResourceNotFoundException("Không tìm thấy một hoặc nhiều bài viết đã chọn.");
        }
        return posts;
    }

    @Override
    @Transactional(readOnly = true)
    public ResPostDTO getPostBySlug(String slug) {
        boolean isStaff = this.permissionService.hasPermission("post", "VIEW")
                || this.permissionService.hasPermission("post-review", "VIEW");

        Post post;
        if (isStaff) {
            post = this.postRepository.findBySlug(slug)
                    .orElseThrow(() -> new ResourceNotFoundException("Bài viết không tồn tại"));
        } else {
            post = this.postRepository.findBySlugAndStatus(slug, PostStatusEnum.PUBLISHED)
                    .orElseThrow(() -> new ResourceNotFoundException("Bài viết không tồn tại hoặc chưa được xuất bản"));
        }

        PostCategory category = null;
        if (post.getCategoryId() != null && post.getCategoryId() > 0) {
            category = this.categoryRepository.findById(post.getCategoryId()).orElse(null);
        }

        String authorName = getAuthorName(post.getCreatedBy());
        String ogImageUrl = getOgImageUrl(post);

        ResPostDTO resDTO = this.postMapper.postToResPostDTO(post, category, authorName, ogImageUrl);
        resDTO.setTags(this.postRepository.getTagsByPostId(post.getPostId()));
        resDTO.setMediaList(this.postRepository.getMediaByPostId(post.getPostId()));
        if (isStaff) {
            populateReviews(resDTO, post.getPostId());
        }

        return resDTO;
    }

    @Override
    @Transactional(readOnly = true)
    public ResPostDTO getPublicPostBySlug(String slug) {
        Post post = this.postRepository.findBySlugAndStatus(slug, PostStatusEnum.PUBLISHED)
                .orElseThrow(() -> new ResourceNotFoundException("Bài viết không tồn tại hoặc chưa được xuất bản"));

        PostCategory category = null;
        if (post.getCategoryId() != null && post.getCategoryId() > 0) {
            category = this.categoryRepository.findById(post.getCategoryId()).orElse(null);
        }

        String authorName = getAuthorName(post.getCreatedBy());
        String ogImageUrl = getOgImageUrl(post);
        ResPostDTO resDTO = this.postMapper.postToResPostDTO(post, category, authorName, ogImageUrl);
        resDTO.setTags(this.postRepository.getTagsByPostId(post.getPostId()));
        resDTO.setMediaList(this.postRepository.getMediaByPostId(post.getPostId()));
        return resDTO;
    }

    private void populateReviews(ResPostDTO resDTO, long postId) {
        List<IVS.CMS.services.dto.response.ResPostReviewDTO> reviews =
                this.postReviewRepository.findDTOByPostId(postId);
        resDTO.setReviews(reviews);
        resDTO.setLatestReview(reviews.isEmpty() ? null : reviews.get(0));
        reviews.stream()
                .filter(review -> review.getAction() == PostReviewActionEnum.APPROVED)
                .findFirst()
                .ifPresent(review -> resDTO.setApprovedBy(
                        new ResPostDTO.AuthorInfo(review.getReviewerId(), review.getReviewerName())));
        this.postRepository.findById(postId).ifPresent(post -> {
            if (post.getUpdatedBy() != null) {
                resDTO.setUpdatedBy(new ResPostDTO.AuthorInfo(
                        post.getUpdatedBy(),
                        getAuthorName(post.getUpdatedBy())));
            }
        });
    }

    private void requirePublishingPermission() {
        if (!this.permissionService.hasPermission("post", "UPDATE")) {
            throw new IVS.CMS.services.error.ForbiddenException("Bạn không có quyền xuất bản bài viết.");
        }
    }

    private String getAuthorName(Long userId) {
        if (userId == null)
            return "System";
        return this.userRepository.findById(userId).map(User::getFullName).orElse("System");
    }

    private String getOgImageUrl(Post post) {
        if (post.getOgImageId() != null) {
            return "/api/v1/media/" + post.getOgImageId() + "/view";
        }
        if (post.getFeaturedMediaId() != null) {
            return "/api/v1/media/" + post.getFeaturedMediaId() + "/view";
        }
        return null;
    }

    @Override
    @Transactional
    public void updateAllowComments(long id, boolean allowComments) {
        postRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Bài viết không tồn tại"));
        postRepository.updateAllowComments(id, allowComments);
    }
}