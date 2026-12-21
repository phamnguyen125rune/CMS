package IVS.CMS.controllers;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import IVS.CMS.services.dto.request.ReqPostCreateDTO;
import IVS.CMS.services.dto.request.ReqPostFilterDTO;
import IVS.CMS.services.dto.request.ReqPostStatusDTO;
import IVS.CMS.services.dto.request.ReqPostUpdateDTO;
import IVS.CMS.services.dto.response.ResPostDTO;
import IVS.CMS.services.dto.response.ResultPaginationDTO;
import IVS.CMS.services.PostService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/posts")
@RequiredArgsConstructor
public class PostController {
    private final PostService postService;

    @PostMapping
    @PreAuthorize("@permissionService.hasPermission('post', 'CREATE')")
    public ResponseEntity<ResPostDTO> createPost(@Valid @RequestBody ReqPostCreateDTO req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(this.postService.createPost(req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@permissionService.hasPermission('post', 'UPDATE')")
    public ResponseEntity<ResPostDTO> updatePost(
            @PathVariable("id") long id,
            @Valid @RequestBody ReqPostUpdateDTO req) {
        return ResponseEntity.ok(this.postService.updatePost(id, req));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@permissionService.hasPermission('post', 'VIEW') or @permissionService.hasPermission('post-review', 'VIEW')")
    public ResponseEntity<ResPostDTO> getPostById(@PathVariable("id") long id) {
        return ResponseEntity.ok(this.postService.getPostById(id));
    }

    @GetMapping
    @PreAuthorize("@permissionService.hasPermission('post', 'VIEW') or @permissionService.hasPermission('post-review', 'VIEW')")
    public ResponseEntity<ResultPaginationDTO> getAllPosts(
            @ModelAttribute ReqPostFilterDTO filter,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int pageSize) {
        return ResponseEntity.ok(this.postService.getAllPosts(filter, page, pageSize));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@permissionService.hasPermission('post', 'DELETE')")
    public ResponseEntity<Void> deletePost(@PathVariable("id") long id) {
        this.postService.deletePost(id);
        return ResponseEntity.ok().build();
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("@permissionService.hasPermission('post', 'UPDATE')")
    public ResponseEntity<Void> changeStatus(
            @PathVariable("id") long id,
            @RequestBody ReqPostStatusDTO req) {
        this.postService.changeStatus(id, req);
        return ResponseEntity.ok().build();
    }

    @org.springframework.web.bind.annotation.PatchMapping("/{id}/allow-comments")
    @PreAuthorize("@permissionService.hasPermission('post', 'UPDATE')")
    public ResponseEntity<Void> updateAllowComments(
            @PathVariable("id") long id,
            @RequestBody java.util.Map<String, Boolean> body) {
        boolean allowComments = Boolean.TRUE.equals(body.get("allowComments"));
        this.postService.updateAllowComments(id, allowComments);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/slug/{slug}")
    public ResponseEntity<ResPostDTO> getPostBySlug(@PathVariable("slug") String slug) {
        return ResponseEntity.ok(this.postService.getPostBySlug(slug));
    }

    @GetMapping("/public")
    public ResponseEntity<ResultPaginationDTO> getPublicPosts(
            @ModelAttribute ReqPostFilterDTO filter,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int pageSize) {
        return ResponseEntity.ok(this.postService.getPublicPosts(filter, page, pageSize));
    }

    @GetMapping("/public/slug/{slug}")
    public ResponseEntity<ResPostDTO> getPublicPostBySlug(@PathVariable("slug") String slug) {
        return ResponseEntity.ok(this.postService.getPublicPostBySlug(slug));
    }
}