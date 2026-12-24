package IVS.CMS.services.mapper;

import IVS.CMS.domain.Project;
import IVS.CMS.services.dto.request.ReqProjectCreateDTO;
import IVS.CMS.services.dto.request.ReqProjectUpdateDTO;
import IVS.CMS.services.dto.response.ResProjectDTO;
import IVS.CMS.services.dto.response.ResProjectListDTO;
import org.springframework.stereotype.Component;

@Component
public class ProjectMapper {

    public Project reqCreateToProject(ReqProjectCreateDTO dto, String slug, String heroImageUrl, String contentJson) {
        if (dto == null) {
            return null;
        }
        Project project = new Project();
        project.setTitle(dto.getTitle().trim());
        project.setSlug(slug);
        project.setClientName(trimToNull(dto.getClientName()));
        project.setCategoryId(dto.getCategoryId());
        project.setCategory(dto.getCategory() != null ? dto.getCategory().trim() : null);
        project.setYear(trimToNull(dto.getYear()));
        project.setHeroImageUrl(heroImageUrl);
        project.setSummary(trimToNull(dto.getSummary()));
        project.setContentJson(contentJson);
        project.setIsFeatured(Boolean.TRUE.equals(dto.getIsFeatured()));
        project.setDisplayOrder(dto.getDisplayOrder() != null ? dto.getDisplayOrder() : 0);
        project.setIsActive(dto.getIsActive() == null || dto.getIsActive());
        return project;
    }

    public void applyUpdate(Project project, ReqProjectUpdateDTO dto, String slug, String heroImageUrl, String contentJson) {
        project.setTitle(dto.getTitle().trim());
        project.setSlug(slug);
        project.setClientName(trimToNull(dto.getClientName()));
        project.setCategoryId(dto.getCategoryId());
        project.setCategory(dto.getCategory() != null ? dto.getCategory().trim() : null);
        project.setYear(trimToNull(dto.getYear()));
        project.setHeroImageUrl(heroImageUrl);
        project.setSummary(trimToNull(dto.getSummary()));
        project.setContentJson(contentJson);
        if (dto.getIsFeatured() != null) {
            project.setIsFeatured(dto.getIsFeatured());
        }
        if (dto.getDisplayOrder() != null) {
            project.setDisplayOrder(dto.getDisplayOrder());
        }
        if (dto.getIsActive() != null) {
            project.setIsActive(dto.getIsActive());
        }
    }

    public ResProjectDTO projectToResProjectDTO(Project project) {
        if (project == null) {
            return null;
        }
        ResProjectDTO dto = new ResProjectDTO();
        dto.setProjectId(project.getProjectId());
        dto.setTitle(project.getTitle());
        dto.setSlug(project.getSlug());
        dto.setClientName(project.getClientName());
        dto.setCategoryId(project.getCategoryId());
        dto.setCategory(project.getCategory());
        dto.setYear(project.getYear());
        dto.setHeroImageUrl(project.getHeroImageUrl());
        dto.setSummary(project.getSummary());
        dto.setContentJson(project.getContentJson());
        dto.setIsFeatured(project.getIsFeatured());
        dto.setDisplayOrder(project.getDisplayOrder());
        dto.setIsActive(project.getIsActive());
        dto.setCreatedAt(project.getCreatedAt());
        dto.setCreatedBy(project.getCreatedBy());
        dto.setUpdatedAt(project.getUpdatedAt());
        dto.setUpdatedBy(project.getUpdatedBy());
        return dto;
    }

    public ResProjectListDTO projectToResProjectListDTO(Project project) {
        if (project == null) {
            return null;
        }
        ResProjectListDTO dto = new ResProjectListDTO();
        dto.setProjectId(project.getProjectId());
        dto.setTitle(project.getTitle());
        dto.setSlug(project.getSlug());
        dto.setClientName(project.getClientName());
        dto.setCategoryId(project.getCategoryId());
        dto.setCategory(project.getCategory());
        dto.setYear(project.getYear());
        dto.setHeroImageUrl(project.getHeroImageUrl());
        dto.setSummary(project.getSummary());
        dto.setIsFeatured(project.getIsFeatured());
        dto.setDisplayOrder(project.getDisplayOrder());
        dto.setIsActive(project.getIsActive());
        dto.setCreatedAt(project.getCreatedAt());
        dto.setCreatedBy(project.getCreatedBy());
        dto.setUpdatedAt(project.getUpdatedAt());
        dto.setUpdatedBy(project.getUpdatedBy());
        return dto;
    }

    private String trimToNull(String val) {
        if (val == null) {
            return null;
        }
        String trimmed = val.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
