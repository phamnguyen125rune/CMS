package IVS.CMS.services.dto.response;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class ResHomeSettingDTO {
    private Long settingId;
    private Integer maxBanners;
    private Integer autoSlideInterval;
    private String aboutJson;
    private String servicesJson;
    private String projectsJson;
    private String testimonialsJson;
    private String newsSectionJson;
    private String ctaJson;
    private String customSectionsJson;
    private String sectionOrderJson;
    private LocalDateTime updatedAt;
    private Long updatedBy;
}
