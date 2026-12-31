package IVS.CMS.controllers;

import IVS.CMS.domain.JobApplication;
import IVS.CMS.services.JobApplicationService;
import IVS.CMS.services.dto.request.ReqCreateJobApplicationDTO;
import IVS.CMS.services.dto.request.ReqIdsDTO;
import IVS.CMS.services.dto.response.PaginationResponseDTO;
import IVS.CMS.services.dto.response.RestResponse;
import IVS.CMS.services.dto.response.JobApplicationCvDTO;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/job-applications")
public class JobApplicationController {
    private final JobApplicationService service;

    public JobApplicationController(JobApplicationService service) {
        this.service = service;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<RestResponse<JobApplication>> create(@Valid @ModelAttribute ReqCreateJobApplicationDTO dto,
            @RequestParam("cv") MultipartFile cv) {
        RestResponse<JobApplication> r = new RestResponse<>();
        r.setStatusCode(201);
        r.setMessage("Gửi hồ sơ ứng tuyển thành công");
        r.setData(service.create(dto, cv));
        return ResponseEntity.status(HttpStatus.CREATED).body(r);
    }

    @GetMapping
    @PreAuthorize("@permissionService.hasPermission('contact','VIEW')")
    public ResponseEntity<RestResponse<PaginationResponseDTO>> getAll(@RequestParam(required = false) String search,
            @RequestParam(defaultValue = "ALL") String status, @RequestParam(required = false) String position,
            @RequestParam(required = false) String fromDate, @RequestParam(required = false) String toDate,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "10") int size) {
        RestResponse<PaginationResponseDTO> r = new RestResponse<>();
        r.setStatusCode(200);
        r.setMessage("Lấy danh sách đơn ứng tuyển thành công");
        r.setData(service.getAll(search, status, position, fromDate, toDate, page, size));
        return ResponseEntity.ok(r);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@permissionService.hasPermission('contact','VIEW')")
    public ResponseEntity<RestResponse<JobApplication>> getById(@PathVariable Long id) {
        RestResponse<JobApplication> r = new RestResponse<>();
        r.setStatusCode(200);
        r.setData(service.getById(id));
        return ResponseEntity.ok(r);
    }

    @GetMapping("/{id}/cv")
    @PreAuthorize("@permissionService.hasPermission('contact','VIEW')")
    public ResponseEntity<byte[]> getCv(@PathVariable Long id, @RequestParam(defaultValue = "false") boolean download) {
        JobApplicationCvDTO cv = service.getCv(id);
        ContentDisposition disposition = download ? ContentDisposition.attachment().filename(cv.getFileName()).build()
                : ContentDisposition.inline().filename(cv.getFileName()).build();
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString()).body(cv.getContent());
    }

    @PatchMapping("/status")
    @PreAuthorize("@permissionService.hasPermission('contact','UPDATE')")
    public ResponseEntity<RestResponse<Integer>> updateStatuses(@Valid @RequestBody ReqIdsDTO request,
            @RequestParam String status, @RequestParam(required = false) String replyMessage) {
        int updated = service.updateStatusMany(request.getIds(), status, replyMessage);
        RestResponse<Integer> r = new RestResponse<>();
        r.setStatusCode(200);
        r.setMessage("Đã cập nhật trạng thái cho " + updated + " đơn ứng tuyển.");
        r.setData(updated);
        return ResponseEntity.ok(r);
    }

    @DeleteMapping
    @PreAuthorize("@permissionService.hasPermission('contact','DELETE')")
    public ResponseEntity<RestResponse<Integer>> deleteMany(@Valid @RequestBody ReqIdsDTO request) {
        int deleted = service.deleteMany(request.getIds());
        RestResponse<Integer> r = new RestResponse<>();
        r.setStatusCode(200);
        r.setMessage("Đã xóa " + deleted + " đơn ứng tuyển.");
        r.setData(deleted);
        return ResponseEntity.ok(r);
    }
}
