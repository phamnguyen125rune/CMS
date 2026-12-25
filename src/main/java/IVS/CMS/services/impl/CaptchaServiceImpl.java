package IVS.CMS.services.impl;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import IVS.CMS.domain.User;
import IVS.CMS.repositories.UserRepository;
import IVS.CMS.services.CaptchaService;
import IVS.CMS.services.SecuritySettingsService;
import IVS.CMS.services.dto.security.SecuritySettingsDTO.CaptchaSettings;
import IVS.CMS.services.error.BadRequestException;

@Service
public class CaptchaServiceImpl implements CaptchaService {

    private static final Logger log = LoggerFactory.getLogger(CaptchaServiceImpl.class);
    private static final String TURNSTILE_VERIFY_URL = "https://challenges.cloudflare.com/turnstile/v0/siteverify";

    private final SecuritySettingsService securitySettingsService;
    private final UserRepository userRepository;
    private final RestTemplate restTemplate;

    @Value("${CLOUDFLARE_TURNSTILE_SECRET_KEY:}")
    private String turnstileSecretKey;

    public CaptchaServiceImpl(
            SecuritySettingsService securitySettingsService,
            UserRepository userRepository) {
        this.securitySettingsService = securitySettingsService;
        this.userRepository = userRepository;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(5000);
        requestFactory.setReadTimeout(8000);
        this.restTemplate = new RestTemplate(requestFactory);
    }

    @Override
    public void verifyLoginCaptcha(String token, String loginId, String remoteIp) {
        CaptchaSettings captcha = securitySettingsService.getCaptchaSettings();
        if (!captcha.isEnabled()) {
            return;
        }
        String mode = captcha.getLoginMode() != null ? captcha.getLoginMode().trim().toUpperCase() : "OFF";
        if ("OFF".equals(mode)) {
            return;
        }
        if ("AFTER_FAILS".equals(mode)) {
            User user = loginId != null && !loginId.isBlank()
                    ? userRepository.findByEmailOrEmployeeCodeIncludeDeleted(loginId.trim())
                    : null;
            int failedAttempts = user != null && user.getFailedLoginAttempts() != null
                    ? user.getFailedLoginAttempts()
                    : 0;
            if (failedAttempts < captcha.getLoginFailThreshold()) {
                return;
            }
        }
        verifyToken(token, remoteIp);
    }

    @Override
    public void verifyForgotPasswordCaptcha(String token, String remoteIp) {
        CaptchaSettings captcha = securitySettingsService.getCaptchaSettings();
        if (!captcha.isEnabled() || !captcha.isForgotPassword()) {
            return;
        }
        verifyToken(token, remoteIp);
    }

    @Override
    public void verifyContactFormCaptcha(String token, String remoteIp) {
        CaptchaSettings captcha = securitySettingsService.getCaptchaSettings();
        if (!captcha.isEnabled() || !captcha.isContactForm()) {
            return;
        }
        verifyToken(token, remoteIp);
    }

    private void verifyToken(String token, String remoteIp) {
        if (turnstileSecretKey == null || turnstileSecretKey.isBlank()) {
            log.warn("Turnstile is enabled in security_settings but CLOUDFLARE_TURNSTILE_SECRET_KEY is missing");
            throw new BadRequestException("Hệ thống chưa cấu hình khóa xác minh CAPTCHA.");
        }
        if (token == null || token.isBlank()) {
            throw new BadRequestException("Vui lòng hoàn tất xác minh CAPTCHA.");
        }

        MultiValueMap<String, String> formData = new LinkedMultiValueMap<>();
        formData.add("secret", turnstileSecretKey.trim());
        formData.add("response", token.trim());
        if (remoteIp != null && !remoteIp.isBlank()) {
            formData.add("remoteip", remoteIp.trim());
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        try {
            ResponseEntity<Map> response = restTemplate.postForEntity(
                    TURNSTILE_VERIFY_URL,
                    new HttpEntity<>(formData, headers),
                    Map.class);
            Map<?, ?> body = response.getBody();
            boolean success = body != null && Boolean.TRUE.equals(body.get("success"));
            if (!success) {
                log.info("Turnstile verification rejected: {}", body != null ? body.get("error-codes") : "empty");
                throw new BadRequestException("Xác minh CAPTCHA không hợp lệ hoặc đã hết hạn.");
            }
        } catch (RestClientException ex) {
            log.warn("Turnstile verification request failed: {}", ex.getMessage());
            throw new BadRequestException("Không thể xác minh CAPTCHA lúc này, vui lòng thử lại.");
        }
    }
}
