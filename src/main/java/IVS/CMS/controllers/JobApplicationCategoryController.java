package IVS.CMS.controllers;

import IVS.CMS.domain.JobApplicationCategory;
import IVS.CMS.services.JobApplicationCategoryService;
import IVS.CMS.services.dto.request.ReqJobApplicationCategoryDTO;
import IVS.CMS.services.dto.request.ReqIdsDTO;
import IVS.CMS.services.dto.response.RestResponse;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1/job-application-categories")
public class JobApplicationCategoryController {
    private final JobApplicationCategoryService service;

    public JobApplicationCategoryController(JobApplicationCategoryService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<RestResponse<List<JobApplicationCategory>>> getAll() {
        RestResponse<List<JobApplicationCategory>> r = new RestResponse<>();
        r.setStatusCode(200);
        r.setMessage("Lấy danh mục đơn ứng tuyển thành công");
        r.setData(service.getAll());
        return ResponseEntity.ok(r);
    }

    @PostMapping
    @PreAuthorize("@permissionService.hasPermission('contact','CREATE')")
    public ResponseEntity<RestResponse<JobApplicationCategory>> create(
            @Valid @RequestBody ReqJobApplicationCategoryDTO dto) {
        RestResponse<JobApplicationCategory> r = new RestResponse<>();
        r.setStatusCode(201);
        r.setMessage("Tạo danh mục đơn ứng tuyển thành công");
        r.setData(service.create(dto));
        return ResponseEntity.status(HttpStatus.CREATED).body(r);
    }

    @PutMapping("/{id}")
    @PreAuthorize("@permissionService.hasPermission('contact','UPDATE')")
    public ResponseEntity<RestResponse<JobApplicationCategory>> update(@PathVariable Long id,
            @Valid @RequestBody ReqJobApplicationCategoryDTO dto) {
        RestResponse<JobApplicationCategory> r = new RestResponse<>();
        r.setStatusCode(200);
        r.setMessage("Cập nhật danh mục đơn ứng tuyển thành công");
        r.setData(service.update(id, dto));
        return ResponseEntity.ok(r);
    }

    @DeleteMapping
    @PreAuthorize("@permissionService.hasPermission('contact','DELETE')")
    public ResponseEntity<RestResponse<Integer>> deleteMany(@Valid @RequestBody ReqIdsDTO request) {
        int deleted = service.deleteMany(request.getIds());
        RestResponse<Integer> r = new RestResponse<>();
        r.setStatusCode(200);
        r.setMessage("Đã xóa " + deleted + " danh mục đơn ứng tuyển.");
        r.setData(deleted);
        return ResponseEntity.ok(r);
    }
}
