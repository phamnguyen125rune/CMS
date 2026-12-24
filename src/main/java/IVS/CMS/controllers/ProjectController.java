package IVS.CMS.controllers;

import IVS.CMS.services.ProjectService;
import IVS.CMS.services.dto.request.ReqProjectCreateDTO;
import IVS.CMS.services.dto.request.ReqProjectFilterDTO;
import IVS.CMS.services.dto.request.ReqProjectStatusDTO;
import IVS.CMS.services.dto.request.ReqProjectUpdateDTO;
import IVS.CMS.services.dto.response.ResProjectDTO;
import IVS.CMS.services.dto.response.ResProjectListDTO;
import IVS.CMS.services.dto.response.ResultPaginationDTO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projectService;

    // ADMIN API

    @PostMapping
    @PreAuthorize("@permissionService.hasPermission('project', 'CREATE')")
    public ResponseEntity<ResProjectDTO> createProject(@Valid @RequestBody ReqProjectCreateDTO req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(projectService.createProject(req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@permissionService.hasPermission('project', 'UPDATE')")
    public ResponseEntity<ResProjectDTO> updateProject(
            @PathVariable("id") long id,
            @Valid @RequestBody ReqProjectUpdateDTO req) {
        return ResponseEntity.ok(projectService.updateProject(id, req));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@permissionService.hasPermission('project', 'VIEW')")
    public ResponseEntity<ResProjectDTO> getProjectById(@PathVariable("id") long id) {
        return ResponseEntity.ok(projectService.getProjectById(id));
    }

    @GetMapping
    @PreAuthorize("@permissionService.hasPermission('project', 'VIEW')")
    public ResponseEntity<ResultPaginationDTO> getAllProjects(
            @ModelAttribute ReqProjectFilterDTO filter,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int pageSize) {
        return ResponseEntity.ok(projectService.getAllProjects(filter, page, pageSize));
    }

    // Lấy tất cả lĩnh vực đang có (gồm cả dự án đang ẩn) cho dropdown lọc Admin
    @GetMapping("/categories")
    @PreAuthorize("@permissionService.hasPermission('project', 'VIEW')")
    public ResponseEntity<List<String>> getAllCategories() {
        return ResponseEntity.ok(projectService.getAllCategories());
    }

    // Bật/tắt nhanh trạng thái hiển thị (isActive), nổi bật (isFeatured) hoặc thứ tự (displayOrder)
    @PatchMapping("/{id}/status")
    @PreAuthorize("@permissionService.hasPermission('project', 'UPDATE')")
    public ResponseEntity<Void> updateFlags(
            @PathVariable("id") long id,
            @RequestBody ReqProjectStatusDTO req) {
        projectService.updateFlags(id, req);
        return ResponseEntity.ok().build();
    }

    // Xóa dự án theo ID
    @DeleteMapping("/{id}")
    @PreAuthorize("@permissionService.hasPermission('project', 'DELETE')")
    public ResponseEntity<Void> deleteProject(@PathVariable("id") long id) {
        projectService.deleteProject(id);
        return ResponseEntity.ok().build();
    }

    // PUBLIC API 

    @GetMapping("/public")
    public ResponseEntity<ResultPaginationDTO> getPublicProjects(
            @ModelAttribute ReqProjectFilterDTO filter,
            @RequestParam(value = "featured", required = false) Boolean featured,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "8") int pageSize) {
        if (featured != null && filter.getIsFeatured() == null) {
            filter.setIsFeatured(featured);
        }
        return ResponseEntity.ok(projectService.getPublicProjects(filter, page, pageSize));
    }

    @GetMapping("/public/categories")
    public ResponseEntity<List<String>> getPublicCategories() {
        return ResponseEntity.ok(projectService.getPublicCategories());
    }

    @GetMapping("/public/{identifier}")
    public ResponseEntity<ResProjectDTO> getPublicProjectDetail(@PathVariable("identifier") String identifier) {
        return ResponseEntity.ok(projectService.getPublicProjectDetail(identifier));
    }

    @GetMapping("/public/{identifier}/related")
    public ResponseEntity<List<ResProjectListDTO>> getRelatedProjects(
            @PathVariable("identifier") String identifier,
            @RequestParam(value = "limit", defaultValue = "3") int limit) {
        return ResponseEntity.ok(projectService.getRelatedProjects(identifier, limit));
    }
}
