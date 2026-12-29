package IVS.CMS.services.impl;

import java.io.IOException;

import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import IVS.CMS.repositories.AppearanceSettingsRepository;
import IVS.CMS.services.AppearanceSettingsService;
import IVS.CMS.services.dto.request.AppearanceConfig;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AppearanceSettingsServiceImpl implements AppearanceSettingsService {

    private static final String CLIENT_SETTING_KEY = "client";

    private final AppearanceSettingsRepository repository;
    private final ObjectMapper objectMapper;

    @Override
    public AppearanceConfig getClientAppearance() {
        return getAppearance(CLIENT_SETTING_KEY);
    }

    @Override
    public AppearanceConfig updateClientAppearance(AppearanceConfig config, Long userId) {
        save(CLIENT_SETTING_KEY, null, config, userId);
        return config;
    }

    @Override
    public AppearanceConfig getAdminAppearance(Long userId) {
        return getAppearance(adminSettingKey(userId));
    }

    @Override
    public AppearanceConfig updateAdminAppearance(AppearanceConfig config, Long userId) {
        save(adminSettingKey(userId), userId, config, userId);
        return config;
    }

    private AppearanceConfig getAppearance(String settingKey) {
        return repository.findByKey(settingKey)
                .map(this::deserialize)
                .orElseGet(AppearanceConfig::defaults);
    }

    private void save(String settingKey, Long userId, AppearanceConfig config, Long updatedBy) {
        try {
            repository.upsert(settingKey, userId, objectMapper.writeValueAsString(config), updatedBy);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Không thể tuần tự hóa cấu hình giao diện.", exception);
        }
    }

    private AppearanceConfig deserialize(String json) {
        try {
            AppearanceConfig raw = objectMapper.readValue(json, AppearanceConfig.class);
            String normalizedFont = switch (raw.fontFamily()) {
                case "system" -> "inter";
                case "serif" -> "beVietnamPro";
                case "mono" -> "roboto";
                default -> raw.fontFamily();
            };
            if (normalizedFont.equals(raw.fontFamily())) {
                return raw;
            }
            return new AppearanceConfig(
                    raw.themeMode(),
                    raw.primaryColor(),
                    normalizedFont,
                    raw.layoutPreset(),
                    raw.adminContentPadding());
        } catch (IOException exception) {
            throw new IllegalStateException("Cấu hình giao diện đã lưu không hợp lệ.", exception);
        }
    }

    private String adminSettingKey(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("Không xác định được tài khoản quản trị.");
        }
        return "admin:" + userId;
    }
}
