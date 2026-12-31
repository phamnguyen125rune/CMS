package IVS.CMS.controllers;

import IVS.CMS.services.dto.response.RestResponse;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeFlow;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeRequestUrl;
import com.google.api.client.googleapis.auth.oauth2.GoogleClientSecrets;
import com.google.api.client.googleapis.auth.oauth2.GoogleTokenResponse;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

@RestController
@RequestMapping("/api/v1/gmail/oauth")
public class GmailAuthController {

    private static final Logger log = LoggerFactory.getLogger(GmailAuthController.class);

    @Value("${google.client.id}")
    private String clientId;

    @Value("${google.client.secret}")
    private String clientSecret;

    @Value("${google.redirect.uri}")
    private String redirectUri;

    @Value("${google.frontend.redirect:http://localhost:3000/vi/admin/bieu-mau}")
    private String frontendRedirect;

    @Value("${CMS.auth.refresh-cookie-secure:false}")
    private boolean cookieSecure;

    private static final String OAUTH_STATE_COOKIE = "gmail_oauth_state";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    // Biến lưu tạm Refresh Token vừa nhận để GmailService dùng ngay lập tức
    private static String CURRENT_REFRESH_TOKEN = "";

    public static String getStoredRefreshToken() {
        return CURRENT_REFRESH_TOKEN;
    }

    private static final List<String> SCOPES = Collections.singletonList("https://mail.google.com/");

    /**
     * 1. Trả về link xác thực Google để Next.js mở hoặc redirect
     */
    @GetMapping({"/authorize", "/authorize-url"})
    @PreAuthorize("@permissionService.hasPermission('contact', 'UPDATE')")
    public ResponseEntity<RestResponse<String>> authorize(HttpServletResponse httpResponse) {
        String state = generateOAuthState();
        ResponseCookie stateCookie = ResponseCookie.from(OAUTH_STATE_COOKIE, state)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Lax")
                .path("/api/v1/gmail/oauth/callback")
                .maxAge(300)
                .build();
        httpResponse.addHeader(HttpHeaders.SET_COOKIE, stateCookie.toString());

        GoogleAuthorizationCodeRequestUrl url = new GoogleAuthorizationCodeRequestUrl(
                clientId,
                redirectUri,
                SCOPES
        )
        .setState(state)
        .setAccessType("offline")
        .set("prompt", "consent");

        RestResponse<String> response = new RestResponse<>();
        response.setStatusCode(HttpStatus.OK.value());
        response.setMessage("Tạo URL cấp quyền Google thành công");
        response.setData(url.build());

        return ResponseEntity.ok(response);
    }

    /**
     * 2. Google redirect về đây kèm mã code xác thực -> Đổi lấy Token -> Tự chuyển hướng về Next.js CMS
     */
    @GetMapping("/callback")
    public void oauthCallback(
            @RequestParam("code") String code,
            @RequestParam(value = "state", required = false) String state,
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {
        String expectedState = readCookie(request, OAUTH_STATE_COOKIE);
        clearStateCookie(response);

        if (!isValidState(expectedState, state)) {
            log.warn("Gmail OAuth callback rejected due to invalid or missing state parameter");
            String separator = frontendRedirect.contains("?") ? "&" : "?";
            response.sendRedirect(frontendRedirect + separator + "error="
                    + java.net.URLEncoder.encode("Invalid OAuth state", StandardCharsets.UTF_8));
            return;
        }

        try {
            GoogleClientSecrets.Details web = new GoogleClientSecrets.Details();
            web.setClientId(clientId);
            web.setClientSecret(clientSecret);

            GoogleClientSecrets clientSecrets = new GoogleClientSecrets().setWeb(web);

            GoogleAuthorizationCodeFlow flow = new GoogleAuthorizationCodeFlow.Builder(
                    new NetHttpTransport(),
                    GsonFactory.getDefaultInstance(),
                    clientSecrets,
                    SCOPES
            ).setAccessType("offline").build();

            // Đổi code lấy Access Token và Refresh Token
            GoogleTokenResponse tokenResponse = flow.newTokenRequest(code)
                    .setRedirectUri(redirectUri)
                    .execute();

            String refreshToken = tokenResponse.getRefreshToken();
            // String accessToken = tokenResponse.getAccessToken();

            if (refreshToken != null && !refreshToken.isBlank()) {
                CURRENT_REFRESH_TOKEN = refreshToken;
                log.info("Received new Gmail OAuth refresh token in memory; persist GOOGLE_REFRESH_TOKEN via environment configuration if needed.");
            } else {
                log.info("Google OAuth completed without issuing a new refresh token (account was previously authorized).");
            }

            // Chuyển hướng người dùng quay lại thẳng màn hình quản lý CMS kèm trạng thái
            String separator = frontendRedirect.contains("?") ? "&" : "?";
            response.sendRedirect(frontendRedirect + separator + "gmail_linked=true");

        } catch (Exception e) {
            log.error("Gmail OAuth callback error: {}", e.getMessage(), e);
            String separator = frontendRedirect.contains("?") ? "&" : "?";
            String errorMsg = e.getMessage() != null ? e.getMessage() : "Unknown error";
            response.sendRedirect(frontendRedirect + separator + "error=" + java.net.URLEncoder.encode(errorMsg, java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    private String generateOAuthState() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String readCookie(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (name.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private void clearStateCookie(HttpServletResponse response) {
        ResponseCookie cleared = ResponseCookie.from(OAUTH_STATE_COOKIE, "")
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Lax")
                .path("/api/v1/gmail/oauth/callback")
                .maxAge(0)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cleared.toString());
    }

    private boolean isValidState(String expected, String actual) {
        if (expected == null || expected.isBlank() || actual == null || actual.isBlank()) {
            return false;
        }
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8));
    }
}