package IVS.CMS.controllers;

import IVS.CMS.security.SecurityService;
import IVS.CMS.services.AppearanceSettingsService;
import IVS.CMS.services.dto.request.AppearanceConfig;
import IVS.CMS.services.dto.response.RestResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/appearance")
@RequiredArgsConstructor
public class AppearanceSettingsController {

    private final AppearanceSettingsService service;

    @GetMapping("/client")
    public ResponseEntity<RestResponse<AppearanceConfig>> getClientAppearance() {
        return response(service.getClientAppearance(), "Lấy giao diện Client thành công");
    }

    @PutMapping("/client")
    @PreAuthorize("@permissionService.hasPermission('global', 'UPDATE')")
    public ResponseEntity<RestResponse<AppearanceConfig>> updateClientAppearance(
            @Valid @RequestBody AppearanceConfig config) {
        Long userId = currentUserId();
        return response(service.updateClientAppearance(config, userId), "Đã cập nhật giao diện Client");
    }

    @GetMapping("/admin/me")
    public ResponseEntity<RestResponse<AppearanceConfig>> getAdminAppearance() {
        return response(service.getAdminAppearance(currentUserId()), "Lấy giao diện Admin thành công");
    }

    @PutMapping("/admin/me")
    public ResponseEntity<RestResponse<AppearanceConfig>> updateAdminAppearance(
            @Valid @RequestBody AppearanceConfig config) {
        Long userId = currentUserId();
        return response(service.updateAdminAppearance(config, userId), "Đã cập nhật giao diện Admin");
    }

    private Long currentUserId() {
        return SecurityService.getCurrentUserId()
                .orElseThrow(() -> new AccessDeniedException("Không xác định được tài khoản hiện tại."));
    }

    private ResponseEntity<RestResponse<AppearanceConfig>> response(AppearanceConfig data, String message) {
        RestResponse<AppearanceConfig> response = new RestResponse<>();
        response.setStatusCode(HttpStatus.OK.value());
        response.setMessage(message);
        response.setData(data);
        return ResponseEntity.ok(response);
    }
}
