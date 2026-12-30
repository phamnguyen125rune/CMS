package IVS.CMS.services.impl;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import IVS.CMS.config.OtpConfig;
import IVS.CMS.domain.User;
import IVS.CMS.services.dto.request.ReqCustomerRegisterDTO;
import IVS.CMS.services.dto.request.ReqResetPasswordWithOtpDTO;
import IVS.CMS.services.dto.request.ReqUserCreateDTO;
import IVS.CMS.services.dto.response.ResOtpVerifyDTO;
import IVS.CMS.services.dto.response.ResUserCreateDTO;
import IVS.CMS.repositories.UserRepository;
import IVS.CMS.services.AuthOtpService;
import IVS.CMS.services.PasswordPolicyService;
import IVS.CMS.services.SecuritySettingsService;
import IVS.CMS.services.UserService;
import IVS.CMS.services.dto.security.SecuritySettingsDTO.OtpSettings;
import IVS.CMS.services.error.BadRequestException;
import lombok.Data;

@Service
public class AuthOtpServiceImpl implements AuthOtpService {
    private static final Logger log = LoggerFactory.getLogger(AuthOtpServiceImpl.class);
    private static final String PURPOSE_REGISTER = "REGISTER";
    private static final String PURPOSE_CUSTOMER_REGISTER = "CUSTOMER_REGISTER";
    private static final String PURPOSE_CHANGE_EMAIL = "CHANGE_EMAIL";
    private static final String PURPOSE_RESET_PASSWORD = "RESET_PASSWORD";
    private static final String PURPOSE_MFA_LOGIN = "MFA_LOGIN";

    private final ConcurrentMap<String, PendingOtp> otpStore = new ConcurrentHashMap<>();
    private final SecureRandom secureRandom = new SecureRandom();
    private final JavaMailSender mailSender;
    private final UserRepository userRepository;
    private final UserService userService;
    private final OtpConfig otpConfig;
    private final SecuritySettingsService securitySettingsService;
    private final PasswordPolicyService passwordPolicyService;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    public AuthOtpServiceImpl(
            JavaMailSender mailSender,
            UserRepository userRepository,
            UserService userService,
            OtpConfig otpConfig,
            SecuritySettingsService securitySettingsService,
            PasswordPolicyService passwordPolicyService) {
        this.mailSender = mailSender;
        this.userRepository = userRepository;
        this.userService = userService;
        this.otpConfig = otpConfig;
        this.securitySettingsService = securitySettingsService;
        this.passwordPolicyService = passwordPolicyService;
    }

    @Override
    public void sendRegisterOtp(ReqUserCreateDTO req) {
        String email = normalizeEmail(req.getEmail());
        if (this.userRepository.existsByEmail(email)) {
            throw new BadRequestException("Email " + email + " đã tồn tại!");
        }

        ReqUserCreateDTO pendingRegistration = new ReqUserCreateDTO();
        BeanUtils.copyProperties(req, pendingRegistration);
        pendingRegistration.setEmail(email);

        PendingOtp pendingOtp = createPendingOtp(email, PURPOSE_REGISTER);
        pendingOtp.setPendingRegistration(pendingRegistration);

        if (!pendingOtp.isSent()) {
            sendOtpEmail(email, pendingOtp.getCode(), "Xác thực tài khoản CMS",
                    "Mã xác nhận đăng ký tài khoản CMS của bạn là: " + pendingOtp.getCode());
            pendingOtp.setSent(true);
            this.otpStore.put(storeKey(email, PURPOSE_REGISTER), pendingOtp);
        }
    }

    @Override
    @Transactional
    public ResUserCreateDTO verifyRegisterOtp(String email, String otp) {
        String normalizedEmail = normalizeEmail(email);
        PendingOtp pendingOtp = requireValidOtp(normalizedEmail, PURPOSE_REGISTER, otp);
        ReqUserCreateDTO pendingRegistration = pendingOtp.getPendingRegistration();
        if (pendingRegistration == null) {
            throw new BadRequestException("Không tìm thấy thông tin đăng ký");
        }

        this.otpStore.remove(storeKey(normalizedEmail, PURPOSE_REGISTER));
        return this.userService.register(pendingRegistration);
    }

    @Override
    public void sendCustomerRegisterOtp(ReqCustomerRegisterDTO req) {
        String email = normalizeEmail(req.getEmail());
        String phone = isBlank(req.getPhoneNumber()) ? null : req.getPhoneNumber().trim();

        if (this.userRepository.existsByEmail(email)) {
            throw new BadRequestException("Email " + email + " đã tồn tại!");
        }
        if (phone != null && this.userRepository.existsByPhoneNumber(phone)) {
            throw new BadRequestException("Số điện thoại " + phone + " đã được sử dụng!");
        }
        this.passwordPolicyService.validate(req.getPassword());

        ReqCustomerRegisterDTO pendingCustomer = new ReqCustomerRegisterDTO();
        BeanUtils.copyProperties(req, pendingCustomer);
        pendingCustomer.setEmail(email);
        pendingCustomer.setPhoneNumber(phone);
        pendingCustomer.setFullName(req.getFullName().trim());

        PendingOtp pendingOtp = createPendingOtp(email, PURPOSE_CUSTOMER_REGISTER);
        pendingOtp.setPendingCustomerRegistration(pendingCustomer);

        if (!pendingOtp.isSent()) {
            sendOtpEmail(email, pendingOtp.getCode(), "Xác thực đăng ký tài khoản CMS",
                    "Mã xác thực đăng ký tài khoản khách hàng CMS của bạn là: " + pendingOtp.getCode());
            pendingOtp.setSent(true);
            this.otpStore.put(storeKey(email, PURPOSE_CUSTOMER_REGISTER), pendingOtp);
        }
    }

    @Override
    @Transactional
    public ResUserCreateDTO verifyCustomerRegisterOtp(String email, String otp) {
        String normalizedEmail = normalizeEmail(email);
        PendingOtp pendingOtp = requireValidOtp(normalizedEmail, PURPOSE_CUSTOMER_REGISTER, otp.trim());
        ReqCustomerRegisterDTO pendingCustomer = pendingOtp.getPendingCustomerRegistration();
        if (pendingCustomer == null) {
            throw new BadRequestException("Không tìm thấy thông tin đăng ký tài khoản");
        }
        this.otpStore.remove(storeKey(normalizedEmail, PURPOSE_CUSTOMER_REGISTER));
        return this.userService.registerCustomer(pendingCustomer);
    }

    @Override
    public void sendEmailChangeOtp(long userId, String newEmail) {
        String normalizedEmail = normalizeEmail(newEmail);
        if (this.userRepository.existsByEmailForUpdate(userId, normalizedEmail)) {
            throw new BadRequestException("Email " + normalizedEmail + " đã được sử dụng!");
        }
        String scopedEmail = userId + ":" + normalizedEmail;
        PendingOtp pendingOtp = createPendingOtp(scopedEmail, PURPOSE_CHANGE_EMAIL);
        if (!pendingOtp.isSent()) {
            sendOtpEmail(normalizedEmail, pendingOtp.getCode(), "Xác thực đổi email tài khoản CMS",
                    "Mã xác thực đổi email của bạn là: " + pendingOtp.getCode());
            pendingOtp.setSent(true);
            this.otpStore.put(storeKey(scopedEmail, PURPOSE_CHANGE_EMAIL), pendingOtp);
        }
    }

    @Override
    @Transactional
    public User verifyEmailChangeOtp(long userId, String newEmail, String otp) {
        String normalizedEmail = normalizeEmail(newEmail);
        String scopedEmail = userId + ":" + normalizedEmail;
        requireValidOtp(scopedEmail, PURPOSE_CHANGE_EMAIL, otp.trim());
        User updatedUser = this.userService.updateMyEmail(userId, normalizedEmail);
        this.otpStore.remove(storeKey(scopedEmail, PURPOSE_CHANGE_EMAIL));
        return updatedUser;
    }

    @Override
    public void sendForgotPasswordOtp(String email) {
        String normalizedEmail = normalizeEmail(email);
        User user = this.userRepository.findByEmail(normalizedEmail);
        if (user == null) {
            throw new BadRequestException("Email chưa được đăng ký");
        }

        PendingOtp pendingOtp = createPendingOtp(normalizedEmail, PURPOSE_RESET_PASSWORD);

        if (!pendingOtp.isSent()) {
            sendOtpEmail(normalizedEmail, pendingOtp.getCode(), "Khôi phục mật khẩu CMS",
                    "Mã xác minh khôi phục mật khẩu CMS của bạn là: " + pendingOtp.getCode());
            pendingOtp.setSent(true);
            this.otpStore.put(storeKey(normalizedEmail, PURPOSE_RESET_PASSWORD), pendingOtp);
        }
    }

    @Override
    public ResOtpVerifyDTO verifyForgotPasswordOtp(String email, String otp) {
        String normalizedEmail = normalizeEmail(email);
        PendingOtp pendingOtp = requireValidOtp(normalizedEmail, PURPOSE_RESET_PASSWORD, otp);
        String resetToken = UUID.randomUUID().toString();
        OtpSettings otpSettings = securitySettingsService.getOtpSettings();
        pendingOtp.setResetToken(resetToken);
        pendingOtp.setResetTokenExpiresAt(Instant.now().plusSeconds(otpSettings.getResetTokenValidityMinutes() * 60L));
        return new ResOtpVerifyDTO(normalizedEmail, resetToken);
    }

    @Override
    @Transactional
    public void resetPassword(ReqResetPasswordWithOtpDTO req) {
        if (!req.getNewPassword().equals(req.getConfirmPassword())) {
            throw new BadRequestException("Mật khẩu xác nhận không khớp");
        }

        String normalizedEmail = normalizeEmail(req.getEmail());
        PendingOtp pendingOtp = this.otpStore.get(storeKey(normalizedEmail, PURPOSE_RESET_PASSWORD));
        if (pendingOtp == null || pendingOtp.getResetToken() == null) {
            throw new BadRequestException("Vui lòng xác minh mã OTP trước");
        }
        if (Instant.now().isAfter(pendingOtp.getResetTokenExpiresAt())) {
            this.otpStore.remove(storeKey(normalizedEmail, PURPOSE_RESET_PASSWORD));
            throw new BadRequestException("Phiên đặt lại mật khẩu đã hết hạn");
        }
        if (!pendingOtp.getResetToken().equals(req.getResetToken())) {
            throw new BadRequestException("Mã đặt lại mật khẩu không hợp lệ");
        }

        this.userService.resetPasswordByEmail(normalizedEmail, req.getNewPassword());
        this.otpStore.remove(storeKey(normalizedEmail, PURPOSE_RESET_PASSWORD));
    }

    @Override
    public boolean isMailConfigured() {
        return !isBlank(mailUsername) && !isBlank(normalizeAppPassword(mailPassword));
    }

    @Override
    public void sendMfaEmailOtp(String email) {
        String normalizedEmail = normalizeEmail(email);
        PendingOtp pendingOtp = createPendingOtp(normalizedEmail, PURPOSE_MFA_LOGIN);
        if (!pendingOtp.isSent()) {
            sendOtpEmail(
                    normalizedEmail,
                    pendingOtp.getCode(),
                    "Mã xác thực đăng nhập 2 lớp (CMS)",
                    "Mã xác thực 2 lớp của bạn là: " + pendingOtp.getCode()
                            + "\n\nNếu bạn không thực hiện đăng nhập, vui lòng đổi mật khẩu ngay.");
            pendingOtp.setSent(true);
            this.otpStore.put(storeKey(normalizedEmail, PURPOSE_MFA_LOGIN), pendingOtp);
        }
    }

    @Override
    public void verifyMfaEmailOtp(String email, String otp) {
        if (isBlank(otp)) {
            throw new BadRequestException("Vui lòng nhập mã xác thực 6 chữ số");
        }
        String normalizedEmail = normalizeEmail(email);
        requireValidOtp(normalizedEmail, PURPOSE_MFA_LOGIN, otp.trim());
        this.otpStore.remove(storeKey(normalizedEmail, PURPOSE_MFA_LOGIN));
    }

    private PendingOtp createPendingOtp(String email, String purpose) {
        String key = storeKey(email, purpose);
        PendingOtp current = this.otpStore.get(key);
        Instant now = Instant.now();
        if (current != null
                && current.getExpiresAt() != null
                && now.isBefore(current.getExpiresAt())
                && current.getNextResendAt() != null
                && now.isBefore(current.getNextResendAt())) {
            return current;
        }

        String code = String.format("%06d", secureRandom.nextInt(1_000_000));
        PendingOtp pendingOtp = new PendingOtp();
        pendingOtp.setEmail(email);
        pendingOtp.setPurpose(purpose);
        OtpSettings otpSettings = securitySettingsService.getOtpSettings();
        pendingOtp.setCode(code);
        pendingOtp.setExpiresAt(now.plusSeconds(otpSettings.getValidityMinutes() * 60L));
        pendingOtp.setNextResendAt(now.plusSeconds(otpSettings.getResendDelaySeconds()));
        return pendingOtp;
    }

    private PendingOtp requireValidOtp(String email, String purpose, String otp) {
        PendingOtp pendingOtp = this.otpStore.get(storeKey(email, purpose));
        if (pendingOtp == null) {
            throw new BadRequestException("Mã OTP không tồn tại hoặc đã hết hạn");
        }
        if (Instant.now().isAfter(pendingOtp.getExpiresAt())) {
            this.otpStore.remove(storeKey(email, purpose));
            throw new BadRequestException("Mã OTP đã hết hạn");
        }
        OtpSettings otpSettings = securitySettingsService.getOtpSettings();
        if (pendingOtp.getAttempts() >= otpSettings.getMaxAttempts()) {
            this.otpStore.remove(storeKey(email, purpose));
            throw new BadRequestException("Bạn đã nhập sai quá nhiều lần, vui lòng gửi lại mã");
        }
        if (!pendingOtp.getCode().equals(otp)) {
            pendingOtp.setAttempts(pendingOtp.getAttempts() + 1);
            throw new BadRequestException("Mã OTP không chính xác");
        }
        return pendingOtp;
    }

    private void sendOtpEmail(String email, String otp, String subject, String body) {
        String smtpPassword = normalizeAppPassword(mailPassword);
        if (isBlank(mailUsername) || isBlank(smtpPassword)) {
            throw new BadRequestException("Chưa cấu hình Gmail App Password cho hệ thống");
        }

        OtpSettings otpSettings = securitySettingsService.getOtpSettings();
        String senderAddress = isBlank(otpConfig.getMailFrom()) ? mailUsername : otpConfig.getMailFrom();
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(senderAddress);
        message.setTo(email);
        message.setSubject(subject);
        message.setText(body + "\n\nMã có hiệu lực trong " + otpSettings.getValidityMinutes() + " phút.");

        try {
            if (this.mailSender instanceof JavaMailSenderImpl javaMailSender) {
                javaMailSender.setPassword(smtpPassword);
            }
            this.mailSender.send(message);
        } catch (MailException e) {
            log.warn("Could not send OTP email to {} using Gmail account {}: {}", email, mailUsername, e.getMessage());
            throw new BadRequestException("Không gửi được email OTP, vui lòng kiểm tra cấu hình Gmail");
        }
    }

    private String normalizeEmail(String email) {
        if (isBlank(email)) {
            throw new BadRequestException("Email không được để trống");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String storeKey(String email, String purpose) {
        return purpose + ":" + email;
    }

    private String normalizeAppPassword(String password) {
        return password == null ? null : password.replaceAll("\\s+", "");
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    @Data
    private static class PendingOtp {
        private String email;
        private String purpose;
        private String code;
        private Instant expiresAt;
        private Instant nextResendAt;
        private int attempts;
        private boolean sent;
        private ReqUserCreateDTO pendingRegistration;
        private ReqCustomerRegisterDTO pendingCustomerRegistration;
        private String resetToken;
        private Instant resetTokenExpiresAt;

    }
}