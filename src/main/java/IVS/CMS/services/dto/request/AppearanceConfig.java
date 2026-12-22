package IVS.CMS.services.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record AppearanceConfig(
        @NotBlank
        @Pattern(regexp = "light|dark")
        String themeMode,
        @NotBlank
        @Pattern(regexp = "^#[0-9A-Fa-f]{6}$")
        String primaryColor,
        @NotBlank
        @Pattern(regexp = "plusJakarta|system|serif|mono")
        String fontFamily,
        @NotBlank
        @Pattern(regexp = "compact|standard|wide")
        String layoutPreset) {

    public static AppearanceConfig defaults() {
        return new AppearanceConfig("light", "#2563eb", "plusJakarta", "standard");
    }
}
