package IVS.CMS.controllers;

import IVS.CMS.domain.FormDetail;
import IVS.CMS.services.FormDetailService;
import IVS.CMS.services.dto.request.ReqCreateFormDetailDTO;
import IVS.CMS.services.dto.response.PaginationResponseDTO;
import IVS.CMS.services.dto.response.RestResponse;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/form-details")
public class FormDetailController {

    private final FormDetailService formDetailService;

    public FormDetailController(FormDetailService formDetailService) {
        this.formDetailService = formDetailService;
    }

    // Client endpoint: Gửi form liên hệ
    @PostMapping
    public ResponseEntity<RestResponse<FormDetail>> createFormDetail(@Valid @RequestBody ReqCreateFormDetailDTO dto) {
        FormDetail formDetail = formDetailService.createFormDetail(dto);
        RestResponse<FormDetail> response = new RestResponse<>();
        response.setStatusCode(HttpStatus.CREATED.value());
        response.setMessage("Gửi yêu cầu tư vấn thành công");
        response.setData(formDetail);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // Admin endpoint: Lấy danh sách phân trang + search
    @GetMapping
    @PreAuthorize("@permissionService.hasPermission('contact', 'VIEW')")
    public ResponseEntity<RestResponse<PaginationResponseDTO>> getAllFormDetails(
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "status", required = false, defaultValue = "ALL") String status,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size) {
        PaginationResponseDTO data = formDetailService.getAllFormDetails(search, status, page, size);
        RestResponse<PaginationResponseDTO> response = new RestResponse<>();
        response.setStatusCode(HttpStatus.OK.value());
        response.setMessage("Lấy danh sách form liên hệ thành công");
        response.setData(data);
        return ResponseEntity.ok(response);
    }

    // Admin endpoint: Xem chi tiết form liên hệ
    @GetMapping("/{id}")
    @PreAuthorize("@permissionService.hasPermission('contact', 'VIEW')")
    public ResponseEntity<RestResponse<FormDetail>> getFormDetailById(@PathVariable("id") Long id) {
        FormDetail formDetail = formDetailService.getFormDetailById(id);
        RestResponse<FormDetail> response = new RestResponse<>();
        response.setStatusCode(HttpStatus.OK.value());
        response.setMessage("Lấy chi tiết form liên hệ thành công");
        response.setData(formDetail);
        return ResponseEntity.ok(response);
    }

    // Admin endpoint: Xóa form liên hệ
    @DeleteMapping("/{id}")
    @PreAuthorize("@permissionService.hasPermission('contact', 'DELETE')")
    public ResponseEntity<RestResponse<Void>> deleteFormDetail(@PathVariable("id") Long id) {
        formDetailService.deleteFormDetail(id);
        RestResponse<Void> response = new RestResponse<>();
        response.setStatusCode(HttpStatus.OK.value());
        response.setMessage("Xóa form liên hệ thành công");
        return ResponseEntity.ok(response);
    }

    @PatchMapping(value = "/{id}/status", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("@permissionService.hasPermission('contact', 'UPDATE')")
    public ResponseEntity<RestResponse<FormDetail>> updateStatus(
            @PathVariable("id") Long id,
            @RequestParam("status") String status,
            @RequestParam(value = "file", required = false) MultipartFile replyImage) {
        FormDetail formDetail = formDetailService.updateFormDetailStatus(id, status, replyImage);

        RestResponse<FormDetail> response = new RestResponse<>();
        response.setStatusCode(HttpStatus.OK.value());
        response.setMessage("Cập nhật trạng thái thành công");
        response.setData(formDetail);

        return ResponseEntity.ok(response);
    }
    @PostMapping("/sync-gmail")
    @PreAuthorize("@permissionService.hasPermission('contact', 'UPDATE')")
    public ResponseEntity<?> syncGmail() {
        formDetailService.syncEmailsFromGmail();
        return ResponseEntity.ok("Đồng bộ thư mới từ Gmail thành công");
    }
}