package IVS.CMS.services;

import IVS.CMS.services.dto.request.ReqProjectCategoryDTO;
import IVS.CMS.services.dto.response.ResProjectCategoryDTO;

import java.util.List;

public interface ProjectCategoryService {
    ResProjectCategoryDTO createCategory(ReqProjectCategoryDTO req);

    ResProjectCategoryDTO updateCategory(long id, ReqProjectCategoryDTO req);

    ResProjectCategoryDTO getCategoryById(long id);

    List<ResProjectCategoryDTO> getAllCategories();

    List<ResProjectCategoryDTO> getPublicCategories();

    void deleteCategory(long id);
}
