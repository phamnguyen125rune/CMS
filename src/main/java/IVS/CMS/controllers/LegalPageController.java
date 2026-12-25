package IVS.CMS.controllers;

import IVS.CMS.domain.LegalPage;
import IVS.CMS.security.SecurityService;
import IVS.CMS.services.LegalPageService;
import IVS.CMS.services.dto.request.ReqUpdateLegalPageDTO;
import IVS.CMS.services.dto.response.RestResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/legal-pages")
@RequiredArgsConstructor
public class LegalPageController {
    private final LegalPageService service;

    @GetMapping("/{pageKey}")
    public ResponseEntity<RestResponse<LegalPage>> getPage(@PathVariable("pageKey") String pageKey) {
        return ok(service.getPage(pageKey), "Lấy nội dung trang pháp lý thành công");
    }

    @PutMapping("/{pageKey}")
    @PreAuthorize("""
            @permissionService.hasPermission(#pageKey == 'privacy' ? 'privacy-policy' : 'terms-of-use', 'UPDATE')
            or @permissionService.hasPermission(#pageKey == 'privacy' ? 'privacy-policy' : 'terms-of-use', 'CREATE')
            """)
    public ResponseEntity<RestResponse<LegalPage>> savePage(
            @PathVariable("pageKey") String pageKey,
            @Valid @RequestBody ReqUpdateLegalPageDTO request) {
        Long userId = SecurityService.getCurrentUserId().orElse(1L);
        return ok(service.savePage(pageKey, request, userId), "Cập nhật trang pháp lý thành công");
    }

    private <T> ResponseEntity<RestResponse<T>> ok(T data, String message) {
        RestResponse<T> response = new RestResponse<>();
        response.setStatusCode(HttpStatus.OK.value());
        response.setMessage(message);
        response.setData(data);
        return ResponseEntity.ok(response);
    }
}
