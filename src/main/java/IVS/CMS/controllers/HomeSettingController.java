package IVS.CMS.controllers;

import IVS.CMS.security.SecurityService;
import IVS.CMS.services.HomeSettingService;
import IVS.CMS.services.dto.request.ReqHomeSettingDTO;
import IVS.CMS.services.dto.response.ResHomeSettingDTO;
import IVS.CMS.services.dto.response.RestResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/home-settings")
@RequiredArgsConstructor
public class HomeSettingController {

    private final HomeSettingService homeSettingService;

    /**
     * Public API cho Trang chủ lấy cấu hình banner động & nội dung các section.
     */
    @GetMapping
    public ResponseEntity<RestResponse<ResHomeSettingDTO>> getSetting() {
        RestResponse<ResHomeSettingDTO> response = new RestResponse<>();
        response.setStatusCode(HttpStatus.OK.value());
        response.setMessage("Lấy cấu hình trang chủ thành công");
        response.setData(homeSettingService.getSetting());
        return ResponseEntity.ok(response);
    }

    /**
     * Admin: Cập nhật cấu hình banner động & nội dung trang chủ (dùng chung quyền banner/UPDATE).
     */
    @PutMapping
    @PreAuthorize("@permissionService.hasPermission('banner', 'UPDATE')")
    public ResponseEntity<RestResponse<ResHomeSettingDTO>> updateSetting(
            @Valid @RequestBody ReqHomeSettingDTO dto) {
        Long currentUserId = SecurityService.getCurrentUserId().orElse(1L);
        RestResponse<ResHomeSettingDTO> response = new RestResponse<>();
        response.setStatusCode(HttpStatus.OK.value());
        response.setMessage("Cập nhật cấu hình trang chủ thành công");
        response.setData(homeSettingService.updateSetting(dto, currentUserId));
        return ResponseEntity.ok(response);
    }
}
