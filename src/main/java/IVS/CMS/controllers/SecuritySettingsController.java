package IVS.CMS.controllers;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import IVS.CMS.services.SecuritySettingsService;
import IVS.CMS.services.SessionManagementService;
import IVS.CMS.services.dto.security.PublicSecurityPolicyDTO;
import IVS.CMS.services.dto.security.RoleSecurityPolicyDTO;
import IVS.CMS.services.dto.security.RoleSecurityPolicyUpdateDTO;
import IVS.CMS.services.dto.security.SecuritySettingsDTO;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/v1")
public class SecuritySettingsController {

    private final SecuritySettingsService securitySettingsService;
    private final SessionManagementService sessionManagementService;

    public SecuritySettingsController(
            SecuritySettingsService securitySettingsService,
            SessionManagementService sessionManagementService) {
        this.securitySettingsService = securitySettingsService;
        this.sessionManagementService = sessionManagementService;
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

    @GetMapping("/admin/security-settings/roles")
    @PreAuthorize("@permissionService.hasPermission('security', 'VIEW')")
    public ResponseEntity<List<RoleSecurityPolicyDTO>> getRolePolicies() {
        return ResponseEntity.ok(securitySettingsService.getRolePolicies());
    }

    @PutMapping("/admin/security-settings/roles/{roleId}")
    @PreAuthorize("@permissionService.hasPermission('security', 'UPDATE')")
    public ResponseEntity<RoleSecurityPolicyDTO> updateRolePolicy(
            @PathVariable long roleId,
            @RequestBody RoleSecurityPolicyUpdateDTO request) {
        return ResponseEntity.ok(securitySettingsService.updateRolePolicy(roleId, request));
    }

    @PostMapping("/admin/security-settings/revoke-all-sessions")
    @PreAuthorize("@permissionService.hasPermission('security', 'UPDATE')")
    public ResponseEntity<Map<String, Integer>> revokeAllSessions(HttpServletRequest request) {
        int revoked = sessionManagementService.revokeAllSessionsGlobally(request);
        return ResponseEntity.ok(Map.of("revokedCount", revoked));
    }
}
