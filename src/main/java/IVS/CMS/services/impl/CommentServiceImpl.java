package IVS.CMS.services.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import IVS.CMS.domain.Comment;
import IVS.CMS.domain.Post;
import IVS.CMS.domain.constants.PostStatusEnum;
import IVS.CMS.repositories.CommentRepository;
import IVS.CMS.repositories.PostRepository;
import IVS.CMS.security.SecurityService;
import IVS.CMS.services.CommentService;
import IVS.CMS.services.SpamFilterService;
import IVS.CMS.services.dto.request.ReqCommentCreateDTO;
import IVS.CMS.services.dto.request.ReqCommentUpdateDTO;
import IVS.CMS.services.dto.response.ResCommentDTO;
import IVS.CMS.services.error.BadRequestException;
import IVS.CMS.services.error.ForbiddenException;
import IVS.CMS.services.error.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CommentServiceImpl implements CommentService {

    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final IVS.CMS.security.PermissionService permissionService;
    private final SpamFilterService spamFilterService;

    @Override
    @Transactional
    public Comment createComment(ReqCommentCreateDTO req) {
        Long currentUserId = SecurityService.getCurrentUserId()
                .orElseThrow(() -> new ForbiddenException("Vui lòng đăng nhập để bình luận"));

        Post post = postRepository.findById(req.getPostId())
                .orElseThrow(() -> new ResourceNotFoundException("Bài viết không tồn tại"));

        if (post.getStatus() != PostStatusEnum.PUBLISHED) {
            throw new BadRequestException("Chỉ có thể bình luận trên bài viết đã xuất bản");
        }
        if (Boolean.FALSE.equals(post.getAllowComments())) {
            throw new BadRequestException("Bài viết này đã tắt bình luận");
        }

        if (req.getParentId() != null) {
            commentRepository.findById(req.getParentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Bình luận cha không tồn tại"));
        }

        boolean isModerator = permissionService.hasPermission("post", "UPDATE")
                || permissionService.hasPermission("post-review", "CREATE");

        if (!isModerator) {
            spamFilterService.checkRateLimit(currentUserId);
        }

        SpamFilterService.SpamCheckResult spamCheck = spamFilterService.evaluate(req.getCommentText());
        String finalStatus = isModerator ? "approved" : (spamCheck.isSpam() ? "spam" : "pending");

        Comment comment = new Comment();
        comment.setPostId(req.getPostId());
        comment.setParentId(req.getParentId());
        comment.setCommentText(spamCheck.getProcessedText());
        comment.setImageUrl(req.getImageUrl());
        comment.setStatus(finalStatus);
        comment.setCreatedBy(currentUserId);
        comment.setUpdatedBy(currentUserId);

        return commentRepository.save(comment);
    }

    @Override
    @Transactional
    public Comment updateComment(long commentId, ReqCommentUpdateDTO req) {
        Long currentUserId = SecurityService.getCurrentUserId()
                .orElseThrow(() -> new ForbiddenException("Chưa đăng nhập"));

        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Bình luận không tồn tại"));

        if (!comment.getCreatedBy().equals(currentUserId)) {
            throw new ForbiddenException("Bạn không có quyền sửa bình luận này");
        }

        boolean isModerator = permissionService.hasPermission("post", "UPDATE")
                || permissionService.hasPermission("post-review", "CREATE");
        SpamFilterService.SpamCheckResult spamCheck = spamFilterService.evaluate(req.getCommentText());
        String finalStatus = isModerator ? "approved" : (spamCheck.isSpam() ? "spam" : "pending");

        comment.setCommentText(spamCheck.getProcessedText());
        comment.setImageUrl(req.getImageUrl());
        comment.setStatus(finalStatus);
        comment.setUpdatedBy(currentUserId);

        return commentRepository.save(comment);
    }

    @Override
    @Transactional
    public void deleteComment(long commentId) {
        Long currentUserId = SecurityService.getCurrentUserId()
                .orElseThrow(() -> new ForbiddenException("Chưa đăng nhập"));

        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Bình luận không tồn tại"));

        boolean isOwner = comment.getCreatedBy().equals(currentUserId);

        if (!isOwner) {
            throw new ForbiddenException("Bạn không có quyền xóa bình luận này");
        }

        commentRepository.delete(commentId);
    }

    @Override
    @Transactional
    public void changeStatus(long commentId, String status) {
        Long currentUserId = SecurityService.getCurrentUserId()
                .orElseThrow(() -> new ForbiddenException("Chưa đăng nhập"));

        if (!status.matches("^(pending|approved|rejected|spam)$")) {
            throw new BadRequestException("Trạng thái không hợp lệ");
        }

        commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Bình luận không tồn tại"));

        commentRepository.updateStatus(commentId, status, currentUserId);
    }

    @Override
    @Transactional
    public void bulkChangeStatus(List<Long> commentIds, String status) {
        if (commentIds == null || commentIds.isEmpty()) {
            return;
        }
        for (Long id : commentIds) {
            if (id != null) {
                changeStatus(id, status);
            }
        }
    }

    @Override
    public List<ResCommentDTO> getCommentTreeByPostId(long postId, String status, int page, int size) {
        List<ResCommentDTO> tree = getCommentTreeByPostId(postId, status);
        if (size > 0 && page >= 0) {
            int fromIndex = page * size;
            if (fromIndex >= tree.size()) {
                return List.of();
            }
            int toIndex = Math.min(fromIndex + size, tree.size());
            return tree.subList(fromIndex, toIndex);
        }
        return tree;
    }

    @Override
    public List<ResCommentDTO> getCommentTreeByPostId(long postId, String status) {
        Long currentUserId = SecurityService.getCurrentUserId().orElse(null);
        List<ResCommentDTO> flatComments = commentRepository.findFlatCommentsByPostId(postId, status, currentUserId);

        Map<Long, ResCommentDTO> map = new HashMap<>();
        List<ResCommentDTO> rootComments = new ArrayList<>();

        for (ResCommentDTO c : flatComments) {
            map.put(c.getCommentId(), c);
        }

        for (ResCommentDTO c : flatComments) {
            if (c.getParentId() == null) {
                rootComments.add(c);
            } else {
                ResCommentDTO parent = map.get(c.getParentId());
                if (parent != null) {
                    parent.getReplies().add(c);
                }
            }
        }
        java.util.Comparator<ResCommentDTO> replyAsc = java.util.Comparator.comparing(
                ResCommentDTO::getCreatedAt,
                java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder()));
        for (ResCommentDTO c : map.values()) {
            if (c.getReplies() != null && c.getReplies().size() > 1) {
                c.getReplies().sort(replyAsc);
            }
        }
        return rootComments;
    }

    @Override
    public List<ResCommentDTO> getAllComments(String status) {
        return commentRepository.findAllComments(status);
    }
}