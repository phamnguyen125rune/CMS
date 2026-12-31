package IVS.CMS.controllers;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import IVS.CMS.services.UserService;
import IVS.CMS.services.dto.request.ReqIdsDTO;
import IVS.CMS.services.dto.request.ReqUpdateProfileDTO;
import IVS.CMS.services.dto.request.ReqUserBulkStatusDTO;
import IVS.CMS.services.dto.request.ReqUserCreateDTO;
import IVS.CMS.services.dto.request.ReqUserUpdateDTO;
import IVS.CMS.services.dto.response.RestResponse;
import IVS.CMS.services.dto.response.ResUserCreateDTO;
import IVS.CMS.services.dto.response.ResUserDTO;
import IVS.CMS.services.dto.response.ResultPaginationDTO;
import jakarta.validation.Valid;

@RestController
@RequestMapping("api/v1/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping
    @PreAuthorize("@permissionService.hasPermission('user', 'CREATE')")
    public ResponseEntity<ResUserCreateDTO> create(@Valid @RequestBody ReqUserCreateDTO user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(this.userService.createUser(user));
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ResUserDTO> getMyProfile() {
        return ResponseEntity.ok(this.userService.getMyProfile());
    }

    @PutMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ResUserDTO> updateMyProfile(@Valid @RequestBody ReqUpdateProfileDTO req) {
        return ResponseEntity.ok(this.userService.updateMyProfile(req));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@permissionService.hasPermission('user', 'VIEW')")
    public ResponseEntity<ResUserDTO> getUserById(@PathVariable("id") Long id) {
        return ResponseEntity.ok(this.userService.getUserById(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@permissionService.hasPermission('user', 'UPDATE')")
    public ReqUserUpdateDTO putUser(@PathVariable("id") Long id, @Valid @RequestBody ReqUserUpdateDTO req) {
        return this.userService.UpdateUser(id, req);
    }

    @PostMapping("/{id}/avatar")
    @PreAuthorize("@permissionService.hasPermission('user', 'UPDATE')")
    public ResponseEntity<Map<String, String>> uploadUserAvatar(
            @PathVariable("id") Long id,
            @RequestParam("file") MultipartFile file) {
        String avatarUrl = this.userService.uploadUserAvatar(id, file);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("avatarUrl", avatarUrl));
    }

    @GetMapping
    @PreAuthorize("@permissionService.hasPermission('user', 'VIEW')")
    public ResponseEntity<ResultPaginationDTO> getAll(
            @RequestParam(value = "page", defaultValue = "1") int pages,
            @RequestParam(value = "size", defaultValue = "10") int pageSize) {
        return ResponseEntity.ok(this.userService.findAll(pages, pageSize));
    }

    @DeleteMapping
    @PreAuthorize("@permissionService.hasPermission('user', 'DELETE')")
    public ResponseEntity<RestResponse<Map<String, Object>>> deleteUsers(@Valid @RequestBody ReqIdsDTO req) {
        List<Long> affectedIds = this.userService.softDeleteUsers(req.getIds());
        return ResponseEntity.ok(buildBulkResponse("Đã chuyển tài khoản vào danh sách đã xóa", affectedIds));
    }

    @DeleteMapping("/hard")
    @PreAuthorize("@permissionService.hasPermission('user', 'DELETE')")
    public ResponseEntity<RestResponse<Map<String, Object>>> hardDeleteUsers(@Valid @RequestBody ReqIdsDTO req) {
        List<Long> affectedIds = this.userService.hardDeleteUsers(req.getIds());
        return ResponseEntity.ok(buildBulkResponse("Đã xóa vĩnh viễn tài khoản", affectedIds));
    }

    @PutMapping("/restore")
    @PreAuthorize("@permissionService.hasPermission('user', 'UPDATE')")
    public ResponseEntity<RestResponse<Map<String, Object>>> restoreUsers(@Valid @RequestBody ReqIdsDTO req) {
        List<Long> affectedIds = this.userService.restoreUsers(req.getIds());
        return ResponseEntity.ok(buildBulkResponse("Khôi phục tài khoản thành công", affectedIds));
    }

    @GetMapping("/deleted")
    @PreAuthorize("@permissionService.hasPermission('user', 'VIEW')")
    public ResponseEntity<List<ResUserDTO>> getDeletedUsers() {
        return ResponseEntity.ok(this.userService.getDeletedUsers());
    }

    @PutMapping("/status")
    @PreAuthorize("@permissionService.hasPermission('user', 'UPDATE')")
    public ResponseEntity<RestResponse<Map<String, Object>>> toggleStatus(@Valid @RequestBody ReqUserBulkStatusDTO req) {
        List<Long> affectedIds = this.userService.toggleUsersStatus(req.getIds(), req.getStatus());
        return ResponseEntity.ok(buildBulkResponse("Cập nhật trạng thái thành công", affectedIds));
    }

    @PutMapping("/reset-password")
    @PreAuthorize("@permissionService.hasPermission('user', 'UPDATE')")
    public ResponseEntity<RestResponse<Map<String, Object>>> resetPassword(@Valid @RequestBody ReqIdsDTO req) {
        List<Long> affectedIds = this.userService.resetUsersPassword(req.getIds());
        return ResponseEntity.ok(buildBulkResponse("Đặt lại mật khẩu thành công", affectedIds));
    }

    private RestResponse<Map<String, Object>> buildBulkResponse(String message, List<Long> affectedIds) {
        RestResponse<Map<String, Object>> response = new RestResponse<>();
        response.setStatusCode(HttpStatus.OK.value());
        response.setMessage(message);
        response.setData(Map.of("affectedCount", affectedIds.size(), "ids", affectedIds));
        return response;
    }

    @PostMapping("/avatar")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, String>> uploadMyAvatar(@RequestParam("file") MultipartFile file) {
        String avatarUrl = this.userService.uploadMyAvatar(file);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("avatarUrl", avatarUrl));
    }

    @DeleteMapping("/avatar")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> removeMyAvatar() {
        this.userService.removeMyAvatar();
        return ResponseEntity.noContent().build();
    }
}