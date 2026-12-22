package IVS.CMS.controllers;

import IVS.CMS.domain.AboutPage;
import IVS.CMS.security.SecurityService;
import IVS.CMS.services.AboutPageService;
import IVS.CMS.services.dto.request.ReqUpdateAboutPageDTO;
import IVS.CMS.services.dto.response.RestResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/about")
@RequiredArgsConstructor
public class AboutPageController {

    private final AboutPageService service;

    @GetMapping("/public")
    public ResponseEntity<RestResponse<AboutPage>> getPublicAboutPage() {
        return ok(service.getAboutPage(true), "Lấy nội dung trang Giới thiệu thành công");
    }

    @GetMapping
    @PreAuthorize("@permissionService.hasPermission('about', 'VIEW')")
    public ResponseEntity<RestResponse<AboutPage>> getAdminAboutPage() {
        return ok(service.getAboutPage(false), "Lấy dữ liệu trang Giới thiệu thành công");
    }

    @PutMapping
    @PreAuthorize("@permissionService.hasPermission('about', 'UPDATE')")
    public ResponseEntity<RestResponse<AboutPage>> updateAboutPage(
            @Valid @RequestBody ReqUpdateAboutPageDTO dto) {
        Long userId = SecurityService.getCurrentUserId().orElse(1L);
        return ok(service.saveOrUpdate(dto, userId), "Cập nhật trang Giới thiệu thành công");
    }

    private <T> ResponseEntity<RestResponse<T>> ok(T data, String message) {
        RestResponse<T> res = new RestResponse<>();
        res.setStatusCode(HttpStatus.OK.value());
        res.setMessage(message);
        res.setData(data);
        return ResponseEntity.ok(res);
    }
}
