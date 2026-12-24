package IVS.CMS.controllers;

import IVS.CMS.services.ProjectCategoryService;
import IVS.CMS.services.dto.request.ReqProjectCategoryDTO;
import IVS.CMS.services.dto.response.ResProjectCategoryDTO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/project-categories")
@RequiredArgsConstructor
public class ProjectCategoryController {

    private final ProjectCategoryService categoryService;

    // ADMIN API

    @GetMapping
    @PreAuthorize("@permissionService.hasPermission('project', 'VIEW')")
    public ResponseEntity<List<ResProjectCategoryDTO>> getAllCategories() {
        return ResponseEntity.ok(categoryService.getAllCategories());
    }

    @GetMapping("/{id}")
    @PreAuthorize("@permissionService.hasPermission('project', 'VIEW')")
    public ResponseEntity<ResProjectCategoryDTO> getCategoryById(@PathVariable("id") long id) {
        return ResponseEntity.ok(categoryService.getCategoryById(id));
    }

    @PostMapping
    @PreAuthorize("@permissionService.hasPermission('project', 'CREATE')")
    public ResponseEntity<ResProjectCategoryDTO> createCategory(@Valid @RequestBody ReqProjectCategoryDTO req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryService.createCategory(req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@permissionService.hasPermission('project', 'UPDATE')")
    public ResponseEntity<ResProjectCategoryDTO> updateCategory(
            @PathVariable("id") long id,
            @Valid @RequestBody ReqProjectCategoryDTO req) {
        return ResponseEntity.ok(categoryService.updateCategory(id, req));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@permissionService.hasPermission('project', 'DELETE')")
    public ResponseEntity<Void> deleteCategory(@PathVariable("id") long id) {
        categoryService.deleteCategory(id);
        return ResponseEntity.ok().build();
    }

    // PUBLIC API

    @GetMapping("/public")
    public ResponseEntity<List<ResProjectCategoryDTO>> getPublicCategories() {
        return ResponseEntity.ok(categoryService.getPublicCategories());
    }
}
