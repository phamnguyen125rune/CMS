package IVS.CMS.services.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record AppearanceConfig(
        @NotBlank
        @Pattern(regexp = "light|dark")
        String themeMode,
        @NotBlank
        @Pattern(regexp = "^#[0-9A-Fa-f]{6}$")
        String primaryColor,
        @NotBlank
        @Pattern(regexp = "inter|beVietnamPro|plusJakarta|roboto")
        String fontFamily,
        @NotBlank
        @Pattern(regexp = "compact|standard|wide")
        String layoutPreset,
        @Valid AdminContentPadding adminContentPadding) {

    public AppearanceConfig {
        if (adminContentPadding == null) {
            adminContentPadding = AdminContentPadding.defaults();
        }
    }

    public static AppearanceConfig defaults() {
        return new AppearanceConfig(
                "light",
                "#2563eb",
                "inter",
                "standard",
                AdminContentPadding.defaults());
    }

    public record AdminContentPadding(
            @NotNull @Valid ContentPadding mobile,
            @NotNull @Valid ContentPadding tablet,
            @NotNull @Valid ContentPadding desktop) {

        public static AdminContentPadding defaults() {
            return new AdminContentPadding(
                    new ContentPadding(16, 8),
                    new ContentPadding(20, 10),
                    new ContentPadding(36, 18));
        }
    }

    public record ContentPadding(
            @Min(0) @Max(128) int horizontal,
            @Min(0) @Max(128) int vertical) {
    }
}
