package IVS.CMS.services.impl;

import IVS.CMS.domain.HomeSetting;
import IVS.CMS.repositories.HomeSettingRepository;
import IVS.CMS.services.HomeSettingService;
import IVS.CMS.services.dto.request.ReqHomeSettingDTO;
import IVS.CMS.services.dto.response.ResHomeSettingDTO;
import IVS.CMS.services.error.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class HomeSettingServiceImpl implements HomeSettingService {

    private static final int DEFAULT_MAX_BANNERS = 5;
    private static final int DEFAULT_AUTO_SLIDE_INTERVAL = 6000;
    private static final String DEFAULT_SECTION_ORDER = "[\"about\",\"services\",\"projects\",\"testimonials\",\"news\",\"cta\"]";

    private final HomeSettingRepository homeSettingRepository;

    @Override
    public ResHomeSettingDTO getSetting() {
        return homeSettingRepository.find()
                .map(this::mapToDTO)
                .orElseGet(this::buildDefaultDTO);
    }

    @Override
    public ResHomeSettingDTO updateSetting(ReqHomeSettingDTO dto, Long updatedBy) {
        if (dto.getAutoSlideInterval() != 0 && dto.getAutoSlideInterval() < 1000) {
            throw new BadRequestException("Thời gian chuyển banner phải là 0 (tắt) hoặc từ 1000ms (1 giây) trở lên");
        }

        HomeSetting setting = new HomeSetting();
        setting.setMaxBanners(dto.getMaxBanners());
        setting.setAutoSlideInterval(dto.getAutoSlideInterval());
        setting.setAboutJson(trimToNull(dto.getAboutJson()));
        setting.setServicesJson(trimToNull(dto.getServicesJson()));
        setting.setProjectsJson(trimToNull(dto.getProjectsJson()));
        setting.setTestimonialsJson(trimToNull(dto.getTestimonialsJson()));
        setting.setNewsSectionJson(trimToNull(dto.getNewsSectionJson()));
        setting.setCtaJson(trimToNull(dto.getCtaJson()));
        setting.setCustomSectionsJson(trimToNull(dto.getCustomSectionsJson()));
        setting.setSectionOrderJson(trimToNull(dto.getSectionOrderJson()) != null
                ? trimToNull(dto.getSectionOrderJson())
                : DEFAULT_SECTION_ORDER);
        setting.setUpdatedBy(updatedBy);

        return mapToDTO(homeSettingRepository.saveOrUpdate(setting));
    }

    private ResHomeSettingDTO mapToDTO(HomeSetting s) {
        ResHomeSettingDTO dto = new ResHomeSettingDTO();
        dto.setSettingId(s.getSettingId());
        dto.setMaxBanners(s.getMaxBanners() != null ? s.getMaxBanners() : DEFAULT_MAX_BANNERS);
        dto.setAutoSlideInterval(s.getAutoSlideInterval() != null ? s.getAutoSlideInterval() : DEFAULT_AUTO_SLIDE_INTERVAL);
        dto.setAboutJson(s.getAboutJson());
        dto.setServicesJson(s.getServicesJson());
        dto.setProjectsJson(s.getProjectsJson());
        dto.setTestimonialsJson(s.getTestimonialsJson());
        dto.setNewsSectionJson(s.getNewsSectionJson());
        dto.setCtaJson(s.getCtaJson());
        dto.setCustomSectionsJson(s.getCustomSectionsJson());
        dto.setSectionOrderJson(s.getSectionOrderJson() != null ? s.getSectionOrderJson() : DEFAULT_SECTION_ORDER);
        dto.setUpdatedAt(s.getUpdatedAt());
        dto.setUpdatedBy(s.getUpdatedBy());
        return dto;
    }

    private ResHomeSettingDTO buildDefaultDTO() {
        ResHomeSettingDTO dto = new ResHomeSettingDTO();
        dto.setSettingId(1L);
        dto.setMaxBanners(DEFAULT_MAX_BANNERS);
        dto.setAutoSlideInterval(DEFAULT_AUTO_SLIDE_INTERVAL);
        dto.setSectionOrderJson(DEFAULT_SECTION_ORDER);
        return dto;
    }

    private String trimToNull(String val) {
        if (val == null) return null;
        String trimmed = val.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
