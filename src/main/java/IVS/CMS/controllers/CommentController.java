package IVS.CMS.controllers;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import IVS.CMS.domain.Comment;
import IVS.CMS.services.CommentService;
import IVS.CMS.services.dto.request.ReqCommentCreateDTO;
import IVS.CMS.services.dto.request.ReqCommentUpdateDTO;
import IVS.CMS.services.dto.response.ResCommentDTO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;
    private final IVS.CMS.security.PermissionService permissionService;

    @GetMapping("/posts/{postId}/comments")
    public ResponseEntity<List<ResCommentDTO>> getPostComments(
            @PathVariable("postId") long postId,
            @RequestParam(value = "status", defaultValue = "approved") String status,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "0") int size) {
        if (!"approved".equalsIgnoreCase(status)
                && !permissionService.hasPermission("post", "UPDATE")
                && !permissionService.hasPermission("post-review", "VIEW")) {
            throw new IVS.CMS.services.error.ForbiddenException("Bạn không có quyền xem bình luận chưa duyệt");
        }
        return ResponseEntity.ok(commentService.getCommentTreeByPostId(postId, status, page, size));
    }

    @GetMapping("/comments")
    @PreAuthorize("@permissionService.hasPermission('post', 'UPDATE') or @permissionService.hasPermission('post-review', 'VIEW')")
    public ResponseEntity<List<ResCommentDTO>> getAllComments(
            @RequestParam(value = "status", required = false) String status) {
        return ResponseEntity.ok(commentService.getAllComments(status));
    }

    @PostMapping("/comments")
    public ResponseEntity<Comment> createComment(@Valid @RequestBody ReqCommentCreateDTO req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(commentService.createComment(req));
    }

    @PutMapping("/comments/{id}")
    public ResponseEntity<Comment> updateComment(
            @PathVariable("id") long id,
            @Valid @RequestBody ReqCommentUpdateDTO req) {
        return ResponseEntity.ok(commentService.updateComment(id, req));
    }

    @DeleteMapping("/comments/{id}")
    public ResponseEntity<Void> deleteComment(@PathVariable("id") long id) {
        commentService.deleteComment(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/comments/{id}/status")
    @PreAuthorize("@permissionService.hasPermission('post', 'UPDATE')")
    public ResponseEntity<Void> changeStatus(
            @PathVariable("id") long id,
            @RequestBody Map<String, String> body) {
        commentService.changeStatus(id, body.get("status"));
        return ResponseEntity.ok().build();
    }

    @PostMapping("/comments/bulk-status")
    @PreAuthorize("@permissionService.hasPermission('post', 'UPDATE')")
    public ResponseEntity<Void> bulkChangeStatus(@RequestBody Map<String, Object> body) {
        Object rawIds = body.get("ids");
        String status = body.get("status") != null ? String.valueOf(body.get("status")) : "";
        if (rawIds instanceof List<?> rawList) {
            List<Long> ids = rawList.stream()
                    .filter(Number.class::isInstance)
                    .map(item -> ((Number) item).longValue())
                    .toList();
            commentService.bulkChangeStatus(ids, status);
        }
        return ResponseEntity.ok().build();
    }
}