package IVS.CMS.controllers;

import IVS.CMS.domain.FormCategory;
import IVS.CMS.services.FormCategoryService;
import IVS.CMS.services.dto.request.ReqCreateFormCategoryDTO;
import IVS.CMS.services.dto.request.ReqUpdateFormCategoryDTO;
import IVS.CMS.services.dto.request.ReqIdsDTO;
import IVS.CMS.services.dto.response.RestResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/form-categories")
public class FormCategoryController {

    private final FormCategoryService formCategoryService;

    public FormCategoryController(FormCategoryService formCategoryService) {
        this.formCategoryService = formCategoryService;
    }

    @PostMapping
    @PreAuthorize("@permissionService.hasPermission('contact', 'CREATE')")
    public ResponseEntity<RestResponse<FormCategory>> createCategory(@Valid @RequestBody ReqCreateFormCategoryDTO dto) {
        FormCategory category = formCategoryService.createCategory(dto);
        RestResponse<FormCategory> response = new RestResponse<>();
        response.setStatusCode(HttpStatus.CREATED.value());
        response.setMessage("Tạo danh mục biểu mẫu thành công");
        response.setData(category);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{id}")
    @PreAuthorize("@permissionService.hasPermission('contact', 'UPDATE')")
    public ResponseEntity<RestResponse<FormCategory>> updateCategory(
            @PathVariable("id") Long id, 
            @Valid @RequestBody ReqUpdateFormCategoryDTO dto) {
        FormCategory category = formCategoryService.updateCategory(id, dto);
        RestResponse<FormCategory> response = new RestResponse<>();
        response.setStatusCode(HttpStatus.OK.value());
        response.setMessage("Cập nhật danh mục biểu mẫu thành công");
        response.setData(category);
        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<RestResponse<List<FormCategory>>> getAllCategories() {
        List<FormCategory> categories = formCategoryService.getAllCategories();
        RestResponse<List<FormCategory>> response = new RestResponse<>();
        response.setStatusCode(HttpStatus.OK.value());
        response.setMessage("Lấy danh sách danh mục biểu mẫu thành công");
        response.setData(categories);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@permissionService.hasPermission('contact', 'VIEW')")
    public ResponseEntity<RestResponse<FormCategory>> getCategoryById(@PathVariable("id") Long id) {
        FormCategory category = formCategoryService.getCategoryById(id);
        RestResponse<FormCategory> response = new RestResponse<>();
        response.setStatusCode(HttpStatus.OK.value());
        response.setMessage("Lấy chi tiết danh mục biểu mẫu thành công");
        response.setData(category);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping
    @PreAuthorize("@permissionService.hasPermission('contact', 'DELETE')")
    public ResponseEntity<RestResponse<Integer>> deleteCategories(@Valid @RequestBody ReqIdsDTO request) {
        try {
            int deleted = formCategoryService.deleteCategories(request.getIds());
            RestResponse<Integer> response = new RestResponse<>();
            response.setStatusCode(HttpStatus.OK.value());
            response.setMessage("Đã xóa " + deleted + " danh mục đơn tư vấn.");
            response.setData(deleted);
            return ResponseEntity.ok(response);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            RestResponse<Integer> response = new RestResponse<>();
            response.setStatusCode(HttpStatus.BAD_REQUEST.value());
            response.setError("Không thể xóa danh mục biểu mẫu");
            response.setMessage("Danh mục đang được sử dụng bởi biểu mẫu liên hệ");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }
    }
}