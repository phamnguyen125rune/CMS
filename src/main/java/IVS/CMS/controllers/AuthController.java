package IVS.CMS.controllers;

import java.util.List;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import IVS.CMS.domain.User;
import IVS.CMS.security.RequestMetadataResolver;
import IVS.CMS.security.SecurityService;
import IVS.CMS.services.AuthOtpService;
import IVS.CMS.services.AuthService;
import IVS.CMS.services.AuthTokenService;
import IVS.CMS.services.CaptchaService;
import IVS.CMS.services.MfaService;
import IVS.CMS.services.SessionEventService;
import IVS.CMS.services.SessionManagementService;
import IVS.CMS.services.UserService;
import IVS.CMS.services.dto.request.ReqChangeEmailVerifyDTO;
import IVS.CMS.services.dto.request.ReqChangePasswordDTO;
import IVS.CMS.services.dto.request.ReqCustomerRegisterDTO;
import IVS.CMS.services.dto.request.ReqCustomerVerifyRegisterDTO;
import IVS.CMS.services.dto.request.ReqEmailDTO;
import IVS.CMS.services.dto.request.ReqLoginDTO;
import IVS.CMS.services.dto.request.ReqOAuthExchangeDTO;
import IVS.CMS.services.dto.request.ReqResetPasswordWithOtpDTO;
import IVS.CMS.services.dto.request.ReqVerifyOtpDTO;
import IVS.CMS.services.dto.response.ResLoginDTO;
import IVS.CMS.services.dto.response.ResOtpVerifyDTO;
import IVS.CMS.services.dto.response.ResUserCreateDTO;
import IVS.CMS.services.dto.security.MfaDTOs;
import IVS.CMS.services.error.BadRequestException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("api/v1")
public class AuthController {

    private final AuthService authService;
    private final AuthTokenService authTokenService;
    private final UserService userService;
    private final AuthOtpService authOtpService;
    private final SessionEventService sessionEventService;
    private final CaptchaService captchaService;
    private final MfaService mfaService;
    private final SessionManagementService sessionManagementService;

    public AuthController(
            AuthService authService,
            AuthTokenService authTokenService,
            UserService userService,
            AuthOtpService authOtpService,
            SessionEventService sessionEventService,
            CaptchaService captchaService,
            MfaService mfaService,
            SessionManagementService sessionManagementService) {
        this.authService = authService;
        this.authTokenService = authTokenService;
        this.userService = userService;
        this.authOtpService = authOtpService;
        this.sessionEventService = sessionEventService;
        this.captchaService = captchaService;
        this.mfaService = mfaService;
        this.sessionManagementService = sessionManagementService;
    }

    @PostMapping("/auth/login")
    public ResponseEntity<ResLoginDTO> login(
            @Valid @RequestBody ReqLoginDTO loginDTO,
            HttpServletRequest request,
            HttpServletResponse response) {
        this.captchaService.verifyLoginCaptcha(loginDTO.getCaptchaToken(), loginDTO.getLoginId(), resolveClientIp(request));
        return ResponseEntity.ok(this.authService.login(loginDTO, response));
    }

    @PostMapping("/auth/oauth/exchange")
    public ResponseEntity<ResLoginDTO> exchangeOAuthCode(
            @Valid @RequestBody ReqOAuthExchangeDTO req,
            HttpServletResponse response) {
        return ResponseEntity.ok(this.authService.exchangeOAuthCode(req.getCode(), response));
    }

    @GetMapping("/auth/refresh")
    public ResponseEntity<ResLoginDTO> getRefreshToken(
            @CookieValue(name = "refresh_token", defaultValue = "abc") String refreshToken,
            HttpServletRequest request,
            HttpServletResponse response) {
        return ResponseEntity.ok(this.authService.refresh(refreshToken, request, response));
    }

    @PostMapping("/auth/mfa/verify")
    public ResponseEntity<ResLoginDTO> verifyMfaChallenge(
            @RequestBody MfaDTOs.VerifyChallengeRequest req,
            HttpServletRequest request,
            HttpServletResponse response) {
        return ResponseEntity.ok(this.mfaService.verifyChallenge(
                req.getMfaTicket(), req.getCode(), request, response));
    }

    @PostMapping("/auth/mfa/resend")
    public ResponseEntity<Void> resendMfaOtp(@RequestBody MfaDTOs.TicketRequest req) {
        this.mfaService.resendChallengeOtp(req.getMfaTicket());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/auth/mfa/setup-ticket/begin")
    public ResponseEntity<MfaDTOs.SetupResponse> beginMfaSetupWithTicket(
            @RequestBody MfaDTOs.TicketRequest req) {
        return ResponseEntity.ok(this.mfaService.beginSetupWithTicket(req.getMfaTicket()));
    }

    @PostMapping("/auth/mfa/setup-ticket/confirm")
    public ResponseEntity<ResLoginDTO> confirmMfaSetupWithTicket(
            @RequestBody MfaDTOs.VerifyChallengeRequest req,
            HttpServletRequest request,
            HttpServletResponse response) {
        return ResponseEntity.ok(this.mfaService.confirmSetupWithTicket(
                req.getMfaTicket(), req.getCode(), request, response));
    }

    @GetMapping("/auth/mfa/status")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<MfaDTOs.StatusResponse> getMfaStatus() {
        return ResponseEntity.ok(this.mfaService.getCurrentUserStatus());
    }

    @PostMapping("/auth/mfa/setup")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<MfaDTOs.SetupResponse> beginMfaSetup() {
        return ResponseEntity.ok(this.mfaService.beginSetupForCurrentUser());
    }

    @PostMapping("/auth/mfa/verify-setup")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<MfaDTOs.RecoveryCodesResponse> confirmMfaSetup(
            @RequestBody MfaDTOs.CodeRequest req) {
        return ResponseEntity.ok(this.mfaService.confirmSetupForCurrentUser(req.getCode()));
    }

    @PostMapping("/auth/mfa/disable")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> disableMfa(@RequestBody MfaDTOs.CodeRequest req) {
        this.mfaService.disableForCurrentUser(req.getCode());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/auth/mfa/recovery-codes/regenerate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<MfaDTOs.RecoveryCodesResponse> regenerateRecoveryCodes(
            @RequestBody MfaDTOs.CodeRequest req) {
        return ResponseEntity.ok(this.mfaService.regenerateRecoveryCodesForCurrentUser(req.getCode()));
    }

    @GetMapping("/auth/sessions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<MfaDTOs.ActiveSessionResponse>> listSessions(
            @CookieValue(name = "refresh_token", defaultValue = "abc") String refreshToken,
            HttpServletRequest request) {
        return ResponseEntity.ok(this.sessionManagementService.listCurrentUserSessions(request, refreshToken));
    }

    @DeleteMapping("/auth/sessions/{sessionId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> revokeSession(@PathVariable long sessionId) {
        this.sessionManagementService.revokeCurrentUserSession(sessionId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/auth/sessions/revoke-others")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Integer>> revokeOtherSessions(
            @CookieValue(name = "refresh_token", defaultValue = "abc") String refreshToken,
            HttpServletRequest request) {
        int revoked = this.sessionManagementService.revokeOtherSessionsForCurrentUser(request, refreshToken);
        return ResponseEntity.ok(Map.of("revokedCount", revoked));
    }

    @GetMapping(value = "/auth/session-events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @PreAuthorize("isAuthenticated()")
    public SseEmitter sessionEvents() {
        return this.sessionEventService.subscribeCurrentUser();
    }

    @PutMapping("/auth/change-password")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody ReqChangePasswordDTO req) {
        this.userService.changePassword(req);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/auth/logout")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> logout(
            @CookieValue(name = "refresh_token", defaultValue = "abc") String refreshToken,
            HttpServletRequest request,
            HttpServletResponse response) {
        this.authService.logout(request, refreshToken, response);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/auth/forgot-password/request-otp")
    public ResponseEntity<Void> requestForgotPasswordOtp(
            @Valid @RequestBody ReqEmailDTO req,
            HttpServletRequest request) {
        this.captchaService.verifyForgotPasswordCaptcha(req.getCaptchaToken(), resolveClientIp(request));
        this.authOtpService.sendForgotPasswordOtp(req.getEmail());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/auth/forgot-password/verify-otp")
    public ResponseEntity<ResOtpVerifyDTO> verifyForgotPasswordOtp(@Valid @RequestBody ReqVerifyOtpDTO req) {
        return ResponseEntity.ok(this.authOtpService.verifyForgotPasswordOtp(req.getEmail(), req.getOtp()));
    }

    @PutMapping("/auth/forgot-password/reset")
    public ResponseEntity<Void> resetForgotPassword(@Valid @RequestBody ReqResetPasswordWithOtpDTO req) {
        this.authOtpService.resetPassword(req);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/auth/customer/register/request-otp")
    public ResponseEntity<Void> requestCustomerRegisterOtp(@Valid @RequestBody ReqCustomerRegisterDTO req) {
        this.authOtpService.sendCustomerRegisterOtp(req);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/auth/customer/register/verify-otp")
    public ResponseEntity<ResUserCreateDTO> verifyCustomerRegisterOtp(
            @Valid @RequestBody ReqCustomerVerifyRegisterDTO req) {
        return ResponseEntity.status(org.springframework.http.HttpStatus.CREATED)
                .body(this.authOtpService.verifyCustomerRegisterOtp(req.getEmail(), req.getOtp()));
    }

    @PostMapping("/auth/change-email/request-otp")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> requestEmailChangeOtp(@Valid @RequestBody ReqEmailDTO req) {
        long currentUserId = SecurityService.getCurrentUserId()
                .orElseThrow(() -> new BadRequestException("Bạn chưa đăng nhập"));
        this.authOtpService.sendEmailChangeOtp(currentUserId, req.getEmail());
        return ResponseEntity.ok().build();
    }

    @PutMapping("/auth/change-email/verify")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ResLoginDTO> verifyEmailChangeOtp(
            @Valid @RequestBody ReqChangeEmailVerifyDTO req,
            HttpServletRequest request,
            HttpServletResponse response) {
        long currentUserId = SecurityService.getCurrentUserId()
                .orElseThrow(() -> new BadRequestException("Bạn chưa đăng nhập"));
        User updatedUser = this.authOtpService.verifyEmailChangeOtp(currentUserId, req.getNewEmail(), req.getOtp());
        return ResponseEntity.ok(this.authTokenService.issueTokens(updatedUser, request, response, null));
    }

    private String resolveClientIp(HttpServletRequest request) {
        return RequestMetadataResolver.resolveClientIp(request);
    }
}