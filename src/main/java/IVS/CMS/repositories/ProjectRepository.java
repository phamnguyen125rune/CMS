package IVS.CMS.repositories;

import IVS.CMS.domain.Project;
import IVS.CMS.services.dto.request.ReqProjectFilterDTO;
import IVS.CMS.services.dto.response.ResProjectListDTO;

import java.util.List;
import java.util.Optional;

public interface ProjectRepository {
    Project save(Project project);

    Optional<Project> findById(long id);

    Optional<String> findTitleById(long id);

    Optional<Project> findActiveById(long id);

    Optional<Project> findActiveBySlug(String slug);

    List<ResProjectListDTO> findAll(ReqProjectFilterDTO filter, int limit, int offset);

    long count(ReqProjectFilterDTO filter);

    List<ResProjectListDTO> findRelatedActive(long excludeProjectId, String category, int limit);

    List<String> findCategories(boolean activeOnly);

    boolean existsBySlug(String slug);

    boolean existsBySlugForUpdate(long id, String slug);

    int updateFlags(long id, Boolean isActive, Boolean isFeatured, Integer displayOrder, Long updatedBy);

    int delete(long id);
}
