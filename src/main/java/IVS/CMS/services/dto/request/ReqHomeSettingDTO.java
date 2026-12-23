package IVS.CMS.services.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReqHomeSettingDTO {

    @NotNull(message = "Số lượng banner tối đa không được để trống")
    @Min(value = 1, message = "Số lượng banner tối đa phải từ 1 đến 20")
    @Max(value = 20, message = "Số lượng banner tối đa phải từ 1 đến 20")
    private Integer maxBanners;

    @NotNull(message = "Thời gian chuyển banner không được để trống")
    @Min(value = 0, message = "Thời gian chuyển banner không được âm (0 để tắt tự chuyển)")
    @Max(value = 60000, message = "Thời gian chuyển banner tối đa 60 giây (60000ms)")
    private Integer autoSlideInterval;

    private String aboutJson;
    private String servicesJson;
    private String projectsJson;
    private String testimonialsJson;
    private String newsSectionJson;
    private String ctaJson;
    private String customSectionsJson;
    private String sectionOrderJson;
}
