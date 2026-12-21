package IVS.CMS.repositories.impl;

import IVS.CMS.domain.HomeSetting;
import IVS.CMS.repositories.HomeSettingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class HomeSettingRepositoryImpl implements HomeSettingRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Override
    public Optional<HomeSetting> find() {
        String sql = """
                SELECT setting_id, max_banners, auto_slide_interval,
                       about_json, services_json, projects_json, testimonials_json,
                       news_section_json, cta_json, custom_sections_json, section_order_json,
                       updated_at, updated_by
                FROM home_settings
                ORDER BY setting_id ASC
                LIMIT 1
                """;

        return jdbcTemplate.query(sql, new MapSqlParameterSource(), (rs, rowNum) -> {
            HomeSetting s = new HomeSetting();
            s.setSettingId(rs.getLong("setting_id"));
            s.setMaxBanners(rs.getInt("max_banners"));
            s.setAutoSlideInterval(rs.getInt("auto_slide_interval"));
            s.setAboutJson(rs.getString("about_json"));
            s.setServicesJson(rs.getString("services_json"));
            s.setProjectsJson(rs.getString("projects_json"));
            s.setTestimonialsJson(rs.getString("testimonials_json"));
            s.setNewsSectionJson(rs.getString("news_section_json"));
            s.setCtaJson(rs.getString("cta_json"));
            s.setCustomSectionsJson(rs.getString("custom_sections_json"));
            s.setSectionOrderJson(rs.getString("section_order_json"));

            Timestamp updatedAt = rs.getTimestamp("updated_at");
            s.setUpdatedAt(updatedAt != null ? updatedAt.toLocalDateTime() : null);

            long updatedBy = rs.getLong("updated_by");
            s.setUpdatedBy(rs.wasNull() ? null : updatedBy);
            return s;
        }).stream().findFirst();
    }

    @Override
    public HomeSetting saveOrUpdate(HomeSetting setting) {
        LocalDateTime now = LocalDateTime.now();
        Optional<HomeSetting> existingOpt = find();

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("maxBanners", setting.getMaxBanners())
                .addValue("autoSlideInterval", setting.getAutoSlideInterval())
                .addValue("aboutJson", setting.getAboutJson())
                .addValue("servicesJson", setting.getServicesJson())
                .addValue("projectsJson", setting.getProjectsJson())
                .addValue("testimonialsJson", setting.getTestimonialsJson())
                .addValue("newsSectionJson", setting.getNewsSectionJson())
                .addValue("ctaJson", setting.getCtaJson())
                .addValue("customSectionsJson", setting.getCustomSectionsJson())
                .addValue("sectionOrderJson", setting.getSectionOrderJson())
                .addValue("updatedAt", Timestamp.valueOf(now))
                .addValue("updatedBy", setting.getUpdatedBy());

        if (existingOpt.isPresent()) {
            params.addValue("settingId", existingOpt.get().getSettingId());
            String updateSql = """
                    UPDATE home_settings
                    SET max_banners = :maxBanners,
                        auto_slide_interval = :autoSlideInterval,
                        about_json = :aboutJson,
                        services_json = :servicesJson,
                        projects_json = :projectsJson,
                        testimonials_json = :testimonialsJson,
                        news_section_json = :newsSectionJson,
                        cta_json = :ctaJson,
                        custom_sections_json = :customSectionsJson,
                        section_order_json = :sectionOrderJson,
                        updated_at = :updatedAt,
                        updated_by = :updatedBy
                    WHERE setting_id = :settingId
                    """;
            jdbcTemplate.update(updateSql, params);
        } else {
            String insertSql = """
                    INSERT INTO home_settings (
                        setting_id, max_banners, auto_slide_interval,
                        about_json, services_json, projects_json, testimonials_json,
                        news_section_json, cta_json, custom_sections_json, section_order_json,
                        updated_at, updated_by
                    ) VALUES (
                        1, :maxBanners, :autoSlideInterval,
                        :aboutJson, :servicesJson, :projectsJson, :testimonialsJson,
                        :newsSectionJson, :ctaJson, :customSectionsJson, :sectionOrderJson,
                        :updatedAt, :updatedBy
                    )
                    """;
            jdbcTemplate.update(insertSql, params);
        }

        return find().orElseThrow(() ->
                new IllegalStateException("Không thể lưu cấu hình trang chủ"));
    }
}
