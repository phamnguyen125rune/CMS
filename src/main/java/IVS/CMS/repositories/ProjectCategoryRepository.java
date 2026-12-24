package IVS.CMS.repositories;

import IVS.CMS.domain.ProjectCategory;
import IVS.CMS.services.dto.response.ResProjectCategoryDTO;

import java.util.List;
import java.util.Optional;

public interface ProjectCategoryRepository {
    ProjectCategory save(ProjectCategory category);

    Optional<ProjectCategory> findById(long id);

    Optional<ProjectCategory> findByNameIgnoreCase(String name);

    List<ResProjectCategoryDTO> findAllWithCount(boolean activeOnly);

    boolean existsBySlug(String slug, Long excludeId);

    long countProjectsUsing(long categoryId);

    int syncProjectCategoryName(long categoryId, String categoryName);

    List<Long> findAllIdsOrdered();

    void updateDisplayOrders(List<Long> orderedIds);

    int delete(long id);
}
