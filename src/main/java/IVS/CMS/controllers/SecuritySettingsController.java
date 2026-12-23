package IVS.CMS.controllers;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import IVS.CMS.services.SecuritySettingsService;
import IVS.CMS.services.dto.security.PublicSecurityPolicyDTO;
import IVS.CMS.services.dto.security.SecuritySettingsDTO;

@RestController
@RequestMapping("/api/v1")
public class SecuritySettingsController {

    private final SecuritySettingsService securitySettingsService;

    public SecuritySettingsController(SecuritySettingsService securitySettingsService) {
        this.securitySettingsService = securitySettingsService;
    }

    @GetMapping("/security/public-policy")
    public ResponseEntity<PublicSecurityPolicyDTO> getPublicPolicy() {
        return ResponseEntity.ok(securitySettingsService.getPublicPolicy());
    }

    @GetMapping("/admin/security-settings")
    @PreAuthorize("@permissionService.hasPermission('security', 'VIEW')")
    public ResponseEntity<SecuritySettingsDTO> getSettings() {
        return ResponseEntity.ok(securitySettingsService.getSettings());
    }

    @PutMapping("/admin/security-settings")
    @PreAuthorize("@permissionService.hasPermission('security', 'UPDATE')")
    public ResponseEntity<SecuritySettingsDTO> updateSettings(@RequestBody SecuritySettingsDTO request) {
        return ResponseEntity.ok(securitySettingsService.updateSettings(request));
    }
}
