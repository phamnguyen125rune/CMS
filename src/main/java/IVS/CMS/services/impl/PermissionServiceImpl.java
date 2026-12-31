package IVS.CMS.services.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import IVS.CMS.audit.events.AuditLogEvent;
import IVS.CMS.domain.Permission;
import IVS.CMS.domain.Role;
import IVS.CMS.domain.User;
import IVS.CMS.repositories.PermissionRepository;
import IVS.CMS.repositories.RoleRepository;
import IVS.CMS.repositories.UserRepository;
import IVS.CMS.security.SecurityService;
import IVS.CMS.services.PermissionService;
import IVS.CMS.services.SessionEventService;
import IVS.CMS.services.dto.request.role.PermissionDTO;
import IVS.CMS.services.dto.request.role.PermissionLinkDTO;
import IVS.CMS.services.dto.request.role.ReqPermissionApiLinkDTO;
import IVS.CMS.services.dto.request.role.ReqPermissionIdDTO;
import IVS.CMS.services.dto.response.role.ResApiActionDTO;
import IVS.CMS.services.error.ConflictException;
import IVS.CMS.services.error.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PermissionServiceImpl implements PermissionService {
    private final PermissionRepository permissionRepository;

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final SessionEventService sessionEventService;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    public List<ResApiActionDTO> getAllApiActions(){
        return permissionRepository.findAllApiAction();
    }


    @Override
    @Transactional
    public String assignPermissionToRoleById(long roleId, ReqPermissionIdDTO req) {
        Role role = roleRepository.findById(roleId);
        if (role == null) {
            throw new ResourceNotFoundException("Role not found");
        }
        if (roleRepository.checkIsSystemRole(roleId)) {
            throw new ConflictException("Can't update permission of system role");
        }
        List<Long> permissionIds = new ArrayList<>();
        for (PermissionDTO item : req.getPermissions()) {
            Permission permission = permissionRepository.findById(item.getApiId(),item.getActionId());
            if (permission == null) {
                throw new ResourceNotFoundException(
                        "Permission doesn't exist"
                );
            }
            permissionIds.add(permission.getPermissionId());
        }
        int rows = permissionRepository.updateRolePermission(role,permissionIds);
        notifyRoleUsersPermissionsUpdated(roleId);
        Long currentUserId = SecurityService.getCurrentUserId().orElse(null);
        eventPublisher.publishEvent(new AuditLogEvent(
                currentUserId,
                "PERMISSION",
                roleId,
                "UPDATE_ROLE_PERMISSIONS",
                Map.of("roleName", role.getRoleName(), "permissions", req.getPermissions()),
                Map.of("permissionIds", permissionIds, "updatedRows", rows),
                200));

        return PermissionMessage(rows);
    }


    @Override
    @Transactional
    public String assignPermissionToRoleByApiLink(long roleId, ReqPermissionApiLinkDTO req) {
        Role role = roleRepository.findById(roleId);
        if (role == null) {
            throw new ResourceNotFoundException("Role not found");
        }
        if (roleRepository.checkIsSystemRole(roleId)) {
            throw new ConflictException("Can't update permission of system role");
        }
        List<Long> permissionIds = new ArrayList<>();
        for (PermissionLinkDTO item : req.getPermissions()) {
            Permission permission = permissionRepository.findByLinkApi(item.getApiLink(), item.getActionName());
            if (permission == null) {
                throw new ResourceNotFoundException(
                        "Permission doesn't exist"
                );
            }
            permissionIds.add(permission.getPermissionId());
        }
        int rows = permissionRepository.updateRolePermission(role,permissionIds);
        notifyRoleUsersPermissionsUpdated(roleId);
        Long currentUserId = SecurityService.getCurrentUserId().orElse(null);
        eventPublisher.publishEvent(new AuditLogEvent(
                currentUserId,
                "PERMISSION",
                roleId,
                "UPDATE_ROLE_PERMISSIONS",
                Map.of("roleName", role.getRoleName(), "permissions", req.getPermissions()),
                Map.of("permissionIds", permissionIds, "updatedRows", rows),
                200));

        return PermissionMessage(rows);
    }

    private void notifyRoleUsersPermissionsUpdated(long roleId) {
        List<Long> affectedUserIds = userRepository.findByRoleId(roleId).stream()
                .map(User::getUserId)
                .filter(id -> id != null && id > 0)
                .toList();
        sessionEventService.notifyPermissionsUpdated(affectedUserIds);
    }

    private String PermissionMessage(int rows){
        if (rows > 0) {
            return "Gán permission cho role thành công!!!";
        }
        return "Thất bại gán permission cho role!!!";
    }

    @Override 
    public boolean checkPermission(String apiLink, String actionName){
        Long currentUserId = SecurityService.getCurrentUserId()
            .orElseThrow(() -> new RuntimeException("User chưa đăng nhập"));

        return permissionRepository.hasPermission(currentUserId, apiLink, actionName);
    }
}