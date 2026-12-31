package IVS.CMS.services.impl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import IVS.CMS.audit.events.AuditLogEvent;
import IVS.CMS.domain.Role;
import IVS.CMS.domain.User;
import IVS.CMS.repositories.RoleRepository;
import IVS.CMS.security.SecurityService;
import IVS.CMS.services.RoleService;
import IVS.CMS.services.SessionEventService;
import IVS.CMS.services.dto.request.role.ReqRoleDTO;
import IVS.CMS.services.dto.response.role.ResRoleDTO;
import IVS.CMS.services.error.ConflictException;
import IVS.CMS.services.error.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;



@Service
@RequiredArgsConstructor
public class RoleServiceImpl implements RoleService {
    
    final RoleRepository roleRepository;
    private final SessionEventService sessionEventService;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    public Role createRole(ReqRoleDTO req) {
        if (roleRepository.findByRoleName(req.getRoleName()) != null) {
            throw new ConflictException("Role name already exists");
        }
        Long currentUserId = SecurityService.getCurrentUserId().orElse(null);
        Role role = new Role();
        role.setRoleName(req.getRoleName());
        role.setRoleDescription(req.getRoleDescription());
        role.setIsActive(true);
        role.setIsSystem(req.isSystem());
        role.setCreatedAt(LocalDateTime.now());
        role.setCreatedBy(currentUserId);
        Role saved = roleRepository.save(role);
        eventPublisher.publishEvent(new AuditLogEvent(
                currentUserId,
                "ROLE",
                saved.getRoleId(),
                "CREATE",
                req,
                roleSnapshot(saved),
                201));
        return saved;
    }

    @Override
    public List<ResRoleDTO> getAllRoles() {
        return roleRepository.findAll();
    }

    @Override
    public List<User> getUsersByRole(Long id){
        Role role = roleRepository.findById(id);
        if (role == null) {
            throw new ResourceNotFoundException("Role not found");
        }
        return roleRepository.getUsersByRoleId(id);
    }

    @Override 
    public List<User> findUsersNotInRole(String keyword, Long id){
        Role role = roleRepository.findById(id);
        if (role == null) {
            throw new ResourceNotFoundException("Role not found");
        }
        return roleRepository.searchUsersNotInRole(id, keyword);
    }

    @Override
    public String updateUsersRole(List<Long> userIds, Long roleId) {
        if (userIds == null || userIds.isEmpty()) {
            throw new ConflictException("User list cannot be empty");
        }
        Long currentUserId = SecurityService.getCurrentUserId().orElseThrow();

        if (userIds.contains(currentUserId)) {
            throw new ConflictException("Cannot change your own role");
        }
        Role role = roleRepository.findById(roleId);
        if (role == null) {
            throw new ResourceNotFoundException(
                    "Role not found with id " + roleId
            );
        }
        if (!Boolean.TRUE.equals(role.getIsActive())) {
            throw new ConflictException(
                    "Cannot assign users to inactive role"
            );
        }
        int updatedCount = roleRepository.updateUsersRole(userIds, roleId);
        sessionEventService.notifyPermissionsUpdated(userIds);
        eventPublisher.publishEvent(new AuditLogEvent(
                currentUserId,
                "ROLE",
                roleId,
                "ASSIGN_USERS",
                Map.of("roleId", roleId, "userIds", userIds),
                Map.of("roleName", role.getRoleName(), "updatedCount", updatedCount),
                200));
        return "Cập nhật thành công role của " + updatedCount + " user";
    }

    @Override
    public String setUsersToDefaultRole(List<Long> userIds){
        if (userIds == null || userIds.isEmpty()) {
            throw new ConflictException("User list cannot be empty");
        }
        Long currentUserId = SecurityService.getCurrentUserId().orElseThrow();

        if (userIds.contains(currentUserId)) {
            throw new ConflictException("Cannot change your own role");
        }
        int updatedCount = roleRepository.setUsersToDefaultRole(userIds);
        sessionEventService.notifyPermissionsUpdated(userIds);
        eventPublisher.publishEvent(new AuditLogEvent(
                currentUserId,
                "ROLE",
                0L,
                "RESET_USERS_ROLE",
                Map.of("userIds", userIds),
                Map.of("updatedCount", updatedCount),
                200));
        return "Cập nhật thành công role của " + updatedCount + " user";
    }

    @Override
    public Role updateRole(Long id, ReqRoleDTO req) {
        Role role = roleRepository.findById(id);
        if (role == null) {
            throw new ResourceNotFoundException("Role not found");
        }
        Map<String, Object> before = roleSnapshot(role);
        Long currentUserId = SecurityService.getCurrentUserId().orElse(null);
        role.setRoleName(req.getRoleName());
        role.setRoleDescription(req.getRoleDescription());
        role.setIsActive(role.getIsActive()); // Keep the current active status
        role.setUpdatedAt(LocalDateTime.now());
        role.setUpdatedBy(currentUserId);
        Role updated = roleRepository.updateById(role);
        eventPublisher.publishEvent(new AuditLogEvent(
                currentUserId,
                "ROLE",
                id,
                "UPDATE",
                before,
                roleSnapshot(updated),
                200));
        return updated;
    }

    @Override
    public Role updateRoleByRoleName(ReqRoleDTO req) {
        Role role = roleRepository.findByRoleName(req.getRoleName());
        if (role == null) {
            throw new ResourceNotFoundException("Role not found");
        }
        Map<String, Object> before = roleSnapshot(role);
        Long currentUserId = SecurityService.getCurrentUserId().orElse(null);
        role.setRoleName(req.getRoleName());
        role.setRoleDescription(req.getRoleDescription());
        role.setIsActive(role.getIsActive()); // Keep the current active status
        role.setUpdatedAt(LocalDateTime.now());
        role.setUpdatedBy(currentUserId);
        Role updated = roleRepository.updateByRoleName(role);
        eventPublisher.publishEvent(new AuditLogEvent(
                currentUserId,
                "ROLE",
                updated.getRoleId(),
                "UPDATE",
                before,
                roleSnapshot(updated),
                200));
        return updated;
    }

    @Override
    public Role updateActiveRole(Long id){
        Role role = roleRepository.findById(id);
        if (role == null) {
            throw new ResourceNotFoundException("Role not found with id " + id);
        }
        if (roleRepository.checkIsSystemRole(id)) {
            throw new ConflictException("Can't update status of system role");
        }
        Map<String, Object> before = roleSnapshot(role);
        Long currentUserId = SecurityService.getCurrentUserId().orElse(null);
        role.setUpdatedAt(LocalDateTime.now());
        role.setUpdatedBy(currentUserId);

        Role updated = roleRepository.changeRoleStatus(role);
        eventPublisher.publishEvent(new AuditLogEvent(
                currentUserId,
                "ROLE",
                id,
                "TOGGLE_STATUS",
                before,
                roleSnapshot(updated),
                200));
        return updated;
    }

    @Override
    public void deleteRole(Long id){
        Role role = roleRepository.findById(id);
        if (role == null) {
            throw new ResourceNotFoundException("Role not found with id " + id);
        }

        if (roleRepository.checkIsSystemRole(id)) {
            throw new ConflictException("Can't delete system role");
        }
        Map<String, Object> before = roleSnapshot(role);
        Long currentUserId = SecurityService.getCurrentUserId().orElse(null);
        roleRepository.delete(role);
        eventPublisher.publishEvent(new AuditLogEvent(
                currentUserId,
                "ROLE",
                id,
                "DELETE",
                before,
                Map.of("deleted", true),
                200));
    }

    private Map<String, Object> roleSnapshot(Role role) {
        return Map.of(
                "roleId", role.getRoleId(),
                "roleName", role.getRoleName() != null ? role.getRoleName() : "",
                "roleDescription", role.getRoleDescription() != null ? role.getRoleDescription() : "",
                "isActive", Boolean.TRUE.equals(role.getIsActive()));
    }

}