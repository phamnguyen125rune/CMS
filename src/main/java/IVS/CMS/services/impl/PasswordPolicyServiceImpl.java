package IVS.CMS.services.impl;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import IVS.CMS.config.PasswordPolicyConfig;
import IVS.CMS.services.PasswordPolicyService;
import IVS.CMS.services.SecuritySettingsService;
import IVS.CMS.services.dto.security.SecuritySettingsDTO.PasswordSettings;
import IVS.CMS.services.error.BadRequestException;

/**
 * Validates passwords against the active password policy.
 * Reads live policy from SecuritySettingsService (DB with config fallback).
 */
@Service
public class PasswordPolicyServiceImpl implements PasswordPolicyService {

    private final PasswordPolicyConfig baselineConfig;
    private final SecuritySettingsService securitySettingsService;

    public PasswordPolicyServiceImpl(
            PasswordPolicyConfig baselineConfig,
            SecuritySettingsService securitySettingsService) {
        this.baselineConfig = baselineConfig;
        this.securitySettingsService = securitySettingsService;
    }

    @Override
    public void validate(String password) {
        if (password == null || password.isBlank()) {
            throw new BadRequestException("Mật khẩu không được để trống");
        }

        PasswordSettings policy = securitySettingsService.getPasswordSettings();
        List<String> violations = new ArrayList<>();

        int minLength = Math.max(1, policy.getMinLength());
        int maxLength = Math.max(minLength, policy.getMaxLength());

        if (password.length() < minLength) {
            violations.add("tối thiểu " + minLength + " ký tự");
        }
        if (password.length() > maxLength) {
            violations.add("tối đa " + maxLength + " ký tự");
        }
        if (policy.isRequireUppercase() && password.chars().noneMatch(Character::isUpperCase)) {
            violations.add("ít nhất 1 chữ hoa");
        }
        if (policy.isRequireLowercase() && password.chars().noneMatch(Character::isLowerCase)) {
            violations.add("ít nhất 1 chữ thường");
        }

        int requiredDigits = Math.max(policy.getMinDigits(), policy.isRequireDigit() ? 1 : 0);
        if (requiredDigits > 0) {
            long digitCount = password.chars().filter(Character::isDigit).count();
            if (digitCount < requiredDigits) {
                violations.add("ít nhất " + requiredDigits + " chữ số");
            }
        }

        if (policy.isRequireSpecialChar() && !containsSpecialChar(password)) {
            violations.add("ít nhất 1 ký tự đặc biệt");
        }

        if (!violations.isEmpty()) {
            throw new BadRequestException("Mật khẩu chưa đạt yêu cầu: " + String.join(", ", violations));
        }
    }

    private boolean containsSpecialChar(String password) {
        String allowed = baselineConfig.getSpecialChars();
        if (allowed == null || allowed.isEmpty()) {
            return password.chars().anyMatch(ch -> !Character.isLetterOrDigit(ch));
        }
        return password.chars().anyMatch(ch -> allowed.indexOf(ch) >= 0);
    }
}
