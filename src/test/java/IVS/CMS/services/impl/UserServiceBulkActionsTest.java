package IVS.CMS.services.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import IVS.CMS.audit.events.AuditLogEvent;
import IVS.CMS.config.LoginSecurityConfig;
import IVS.CMS.controllers.UserController;
import IVS.CMS.domain.Role;
import IVS.CMS.domain.User;
import IVS.CMS.repositories.RefreshTokenRepository;
import IVS.CMS.repositories.RoleRepository;
import IVS.CMS.repositories.UserRepository;
import IVS.CMS.repositories.impl.UserRepositoryImpl;
import IVS.CMS.repositories.rowMapper.UserRowMapper;
import IVS.CMS.services.FileUploadService;
import IVS.CMS.services.PasswordPolicyService;
import IVS.CMS.services.SessionEventService;
import IVS.CMS.services.UserService;
import IVS.CMS.services.dto.request.ReqIdsDTO;
import IVS.CMS.services.dto.request.ReqUserBulkStatusDTO;
import IVS.CMS.services.dto.response.RestResponse;
import IVS.CMS.services.error.BadRequestException;
import IVS.CMS.services.error.ForbiddenException;
import IVS.CMS.services.error.ResourceNotFoundException;
import IVS.CMS.services.mapper.UserMapper;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

class UserServiceBulkActionsTest {

    private UserRepository userRepository;
    private RoleRepository roleRepository;
    private RefreshTokenRepository refreshTokenRepository;
    private SessionEventService sessionEventService;
    private PasswordEncoder passwordEncoder;
    private ApplicationEventPublisher eventPublisher;
    private LoginSecurityConfig loginSecurityConfig;
    private UserServiceImpl userService;

    private User admin;
    private User u1;
    private User u2;
    private User systemUser;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        roleRepository = mock(RoleRepository.class);
        refreshTokenRepository = mock(RefreshTokenRepository.class);
        sessionEventService = mock(SessionEventService.class);
        passwordEncoder = mock(PasswordEncoder.class);
        eventPublisher = mock(ApplicationEventPublisher.class);
        loginSecurityConfig = new LoginSecurityConfig();

        userService = new UserServiceImpl(
                userRepository,
                roleRepository,
                refreshTokenRepository,
                sessionEventService,
                mock(UserMapper.class),
                passwordEncoder,
                mock(FileUploadService.class),
                eventPublisher,
                loginSecurityConfig,
                mock(PasswordPolicyService.class));

        Role adminRole = new Role();
        adminRole.setRoleId(1L);
        adminRole.setRoleName("Admin");

        Role userRole = new Role();
        userRole.setRoleId(2L);
        userRole.setRoleName("User");

        admin = makeUser(1L, "admin@cms.local", adminRole, false, null);
        u1 = makeUser(10L, "u1@cms.local", userRole, false, null);
        u2 = makeUser(11L, "u2@cms.local", userRole, false, null);
        systemUser = makeUser(20L, "sys@cms.local", userRole, true, null);

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin@cms.local", "n/a"));
        when(userRepository.findByEmail("admin@cms.local")).thenReturn(admin);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void softDeleteUsers_deduplicatesAndDeletesTokensAndPublishesOneAuditLog() {
        when(userRepository.findByIds(List.of(10L, 11L))).thenReturn(List.of(u1, u2));
        when(userRepository.softDeleteByIds(eq(List.of(10L, 11L)), eq(1L), any(LocalDateTime.class))).thenReturn(2);

        List<Long> affected = userService.softDeleteUsers(List.of(10L, 11L, 10L));

        assertEquals(List.of(10L, 11L), affected);
        verify(refreshTokenRepository).deleteByUserIds(List.of(10L, 11L));
        verify(sessionEventService).notifyAccountLocked(10L);
        verify(sessionEventService).notifyAccountLocked(11L);
        verify(eventPublisher).publishEvent(any(AuditLogEvent.class));
    }

    @Test
    void softDeleteUsers_rejectsEmptyAndOver100AndNullIds() {
        assertThrows(BadRequestException.class, () -> userService.softDeleteUsers(List.of()));
        assertThrows(BadRequestException.class, () -> userService.softDeleteUsers(Arrays.asList(10L, null)));
        List<Long> over100 = LongStream.rangeClosed(1, 101).boxed().toList();
        assertThrows(BadRequestException.class, () -> userService.softDeleteUsers(over100));
    }

    @Test
    void softAndHardDeleteUsers_blockSelfProtectedRoleAndSystemUser() {
        when(userRepository.findByIds(List.of(10L, 1L))).thenReturn(List.of(u1, admin));
        assertThrows(ForbiddenException.class, () -> userService.softDeleteUsers(List.of(10L, 1L)));

        when(userRepository.findByIds(List.of(10L, 20L))).thenReturn(List.of(u1, systemUser));
        assertThrows(ForbiddenException.class, () -> userService.softDeleteUsers(List.of(10L, 20L)));

        User d1 = makeUser(10L, "u1@cms.local", u1.getRole(), false, LocalDateTime.now());
        User dAdmin = makeUser(1L, "admin@cms.local", admin.getRole(), false, LocalDateTime.now());
        User dSys = makeUser(20L, "sys@cms.local", systemUser.getRole(), true, LocalDateTime.now());

        when(userRepository.findByIdsIncludeDeleted(List.of(10L, 1L))).thenReturn(List.of(d1, dAdmin));
        assertThrows(ForbiddenException.class, () -> userService.hardDeleteUsers(List.of(10L, 1L)));

        when(userRepository.findByIdsIncludeDeleted(List.of(10L, 20L))).thenReturn(List.of(d1, dSys));
        assertThrows(ForbiddenException.class, () -> userService.hardDeleteUsers(List.of(10L, 20L)));
    }

    @Test
    void softDeleteUsers_throwsWhenMissingUserOrCountMismatch() {
        when(userRepository.findByIds(List.of(10L, 999L))).thenReturn(List.of(u1));
        assertThrows(ResourceNotFoundException.class, () -> userService.softDeleteUsers(List.of(10L, 999L)));

        when(userRepository.findByIds(List.of(10L, 11L))).thenReturn(List.of(u1, u2));
        when(userRepository.softDeleteByIds(eq(List.of(10L, 11L)), eq(1L), any(LocalDateTime.class))).thenReturn(1);
        assertThrows(ForbiddenException.class, () -> userService.softDeleteUsers(List.of(10L, 11L)));
        verify(refreshTokenRepository, never()).deleteByUserIds(anyList());
    }

    @Test
    void lockAndResetPassword_blockSystemUsersAndProtectedRolesWithForbidden() {
        when(userRepository.findByIds(List.of(10L, 20L))).thenReturn(List.of(u1, systemUser));
        assertThrows(ForbiddenException.class, () -> userService.toggleUsersStatus(List.of(10L, 20L), "LOCKED"));
        assertThrows(ForbiddenException.class, () -> userService.resetUsersPassword(List.of(10L, 20L)));

        when(userRepository.findByIds(List.of(10L, 1L))).thenReturn(List.of(u1, admin));
        assertThrows(ForbiddenException.class, () -> userService.toggleUsersStatus(List.of(10L, 1L), "LOCKED"));
        assertThrows(ForbiddenException.class, () -> userService.resetUsersPassword(List.of(10L, 1L)));
    }

    @Test
    void toggleUsersStatus_lockRevokesTokensAndNotifiesAccountLocked() {
        when(userRepository.findByIds(List.of(10L, 11L))).thenReturn(List.of(u1, u2));
        when(userRepository.updateStatusByIds(eq(List.of(10L, 11L)), eq(false), eq(1L), any(LocalDateTime.class))).thenReturn(2);

        List<Long> affected = userService.toggleUsersStatus(List.of(10L, 11L), "LOCKED");
        assertEquals(List.of(10L, 11L), affected);
        verify(refreshTokenRepository).deleteByUserIds(List.of(10L, 11L));
        verify(sessionEventService).notifyAccountLocked(10L);
        verify(sessionEventService).notifyAccountLocked(11L);
    }

    @Test
    void toggleUsersStatus_unlockClearsWithoutLockNotification() {
        when(userRepository.findByIds(List.of(10L, 11L))).thenReturn(List.of(u1, u2));
        when(userRepository.updateStatusByIds(eq(List.of(10L, 11L)), eq(true), eq(1L), any(LocalDateTime.class))).thenReturn(2);

        List<Long> affected = userService.toggleUsersStatus(List.of(10L, 11L), "active");
        assertEquals(List.of(10L, 11L), affected);
        verify(refreshTokenRepository, never()).deleteByUserIds(anyList());
        verify(sessionEventService, never()).notifyAccountLocked(any(Long.class));
    }

    @Test
    void resetUsersPassword_usesSingleMergedUpdateAndEmitsPasswordResetEvent() {
        when(userRepository.findByIds(List.of(10L, 11L))).thenReturn(List.of(u1, u2));
        when(passwordEncoder.encode("123456")).thenReturn("HASHED");
        when(userRepository.updatePasswordAndClearFailuresByIds(eq(List.of(10L, 11L)), eq("HASHED"), eq(1L), any(LocalDateTime.class))).thenReturn(2);

        List<Long> affected = userService.resetUsersPassword(List.of(10L, 11L));

        assertEquals(List.of(10L, 11L), affected);
        verify(userRepository).updatePasswordAndClearFailuresByIds(eq(List.of(10L, 11L)), eq("HASHED"), eq(1L), any(LocalDateTime.class));
        verify(refreshTokenRepository).deleteByUserIds(List.of(10L, 11L));
        verify(sessionEventService).notifyPasswordReset(10L);
        verify(sessionEventService).notifyPasswordReset(11L);
        verify(sessionEventService, never()).notifyAccountLocked(any(Long.class));
    }

    @Test
    void resetUsersPassword_rejectsBlankDefaultPassword() {
        ReflectionTestUtils.setField(loginSecurityConfig, "defaultResetPassword", "   ");
        when(userRepository.findByIds(List.of(10L))).thenReturn(List.of(u1));

        assertThrows(BadRequestException.class, () -> userService.resetUsersPassword(List.of(10L)));
        verify(userRepository, never()).updatePasswordAndClearFailuresByIds(anyList(), any(), any(), any());
    }

    @Test
    void hardDeleteUsers_doesNotCallRedundantRefreshTokenDeleteAndRequiresSoftDeleted() {
        when(userRepository.findByIdsIncludeDeleted(List.of(10L, 11L))).thenReturn(List.of(u1, u2));
        assertThrows(BadRequestException.class, () -> userService.hardDeleteUsers(List.of(10L, 11L)));

        User d1 = makeUser(10L, "u1@cms.local", u1.getRole(), false, LocalDateTime.now());
        User d2 = makeUser(11L, "u2@cms.local", u2.getRole(), false, LocalDateTime.now());
        when(userRepository.findByIdsIncludeDeleted(List.of(10L, 11L))).thenReturn(List.of(d1, d2));
        when(userRepository.hardDeleteByIds(List.of(10L, 11L), 1L)).thenReturn(2);

        List<Long> affected = userService.hardDeleteUsers(List.of(10L, 11L));
        assertEquals(List.of(10L, 11L), affected);
        verify(refreshTokenRepository, never()).deleteByUserIds(anyList());
    }

    @Test
    void restoreUsers_requiresSoftDeletedAndChecksAffectedRows() {
        User d1 = makeUser(10L, "u1@cms.local", u1.getRole(), false, LocalDateTime.now());
        User d2 = makeUser(11L, "u2@cms.local", u2.getRole(), false, LocalDateTime.now());
        when(userRepository.findByIdsIncludeDeleted(List.of(10L, 11L))).thenReturn(List.of(d1, d2));
        when(userRepository.restoreByIds(eq(List.of(10L, 11L)), eq(1L), any(LocalDateTime.class))).thenReturn(2);

        List<Long> affected = userService.restoreUsers(List.of(10L, 11L));
        assertEquals(List.of(10L, 11L), affected);
        verify(eventPublisher).publishEvent(any(AuditLogEvent.class));
    }

    @Test
    void userRepositoryBulkMethods_guardNullAndEmptyLists() {
        NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
        UserRepositoryImpl repo = new UserRepositoryImpl(jdbc, mock(UserRowMapper.class));
        LocalDateTime now = LocalDateTime.now();

        assertEquals(List.of(), repo.findByIds(List.of()));
        assertEquals(List.of(), repo.findByIdsIncludeDeleted(null));
        assertEquals(0, repo.softDeleteByIds(List.of(), 1L, now));
        assertEquals(0, repo.hardDeleteByIds(null, 1L));
        assertEquals(0, repo.restoreByIds(List.of(), 1L, now));
        assertEquals(0, repo.updateStatusByIds(null, true, 1L, now));
        assertEquals(0, repo.updatePasswordAndClearFailuresByIds(List.of(), "hash", 1L, now));
        verifyNoInteractions(jdbc);
    }

    @Test
    void reqIdsAndStatusDtos_validateConstraints() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

        ReqIdsDTO empty = new ReqIdsDTO();
        empty.setIds(List.of());
        assertFalse(validator.validate(empty).isEmpty());

        ReqIdsDTO badItem = new ReqIdsDTO();
        badItem.setIds(Arrays.asList(1L, 0L, null));
        assertEquals(2, validator.validate(badItem).size());

        ReqIdsDTO tooMany = new ReqIdsDTO();
        tooMany.setIds(LongStream.rangeClosed(1, 101).boxed().toList());
        assertFalse(validator.validate(tooMany).isEmpty());

        ReqUserBulkStatusDTO badStatus = new ReqUserBulkStatusDTO();
        badStatus.setIds(List.of(10L));
        badStatus.setStatus("INVALID");
        assertFalse(validator.validate(badStatus).isEmpty());

        ReqUserBulkStatusDTO okStatus = new ReqUserBulkStatusDTO();
        okStatus.setIds(List.of(10L, 11L));
        okStatus.setStatus("locked");
        assertTrue(validator.validate(okStatus).isEmpty());
    }

    @Test
    void userController_wrapsBulkResponsesInRestResponse() {
        UserService svc = mock(UserService.class);
        UserController controller = new UserController(svc);
        ReqIdsDTO req = new ReqIdsDTO();
        req.setIds(List.of(10L, 11L));
        when(svc.softDeleteUsers(List.of(10L, 11L))).thenReturn(List.of(10L, 11L));

        ResponseEntity<RestResponse<Map<String, Object>>> res = controller.deleteUsers(req);
        assertEquals(200, res.getStatusCode().value());
        assertEquals(200, res.getBody().getStatusCode());
        assertEquals(2, res.getBody().getData().get("affectedCount"));
        assertEquals(List.of(10L, 11L), res.getBody().getData().get("ids"));
    }

    private User makeUser(Long id, String email, Role role, boolean isSystem, LocalDateTime deletedAt) {
        User u = new User();
        u.setUserId(id);
        u.setEmail(email);
        u.setRoleId(role.getRoleId());
        u.setRole(role);
        u.setIsActive(true);
        u.setIsSystem(isSystem);
        u.setDeletedAt(deletedAt);
        return u;
    }
}
