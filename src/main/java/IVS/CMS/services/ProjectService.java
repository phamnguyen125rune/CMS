package IVS.CMS.services;

import IVS.CMS.services.dto.request.ReqProjectCreateDTO;
import IVS.CMS.services.dto.request.ReqProjectFilterDTO;
import IVS.CMS.services.dto.request.ReqProjectStatusDTO;
import IVS.CMS.services.dto.request.ReqProjectUpdateDTO;
import IVS.CMS.services.dto.response.ResProjectDTO;
import IVS.CMS.services.dto.response.ResProjectListDTO;
import IVS.CMS.services.dto.response.ResultPaginationDTO;

import java.util.List;

public interface ProjectService {
    ResProjectDTO createProject(ReqProjectCreateDTO req);

    ResProjectDTO updateProject(long id, ReqProjectUpdateDTO req);

    ResProjectDTO getProjectById(long id);

    ResultPaginationDTO getAllProjects(ReqProjectFilterDTO filter, int page, int pageSize);

    ResultPaginationDTO getPublicProjects(ReqProjectFilterDTO filter, int page, int pageSize);

    List<String> getPublicCategories();

    List<String> getAllCategories();

    ResProjectDTO getPublicProjectDetail(String identifier);

    List<ResProjectListDTO> getRelatedProjects(String identifier, int limit);

    void updateFlags(long id, ReqProjectStatusDTO req);

    void deleteProject(long id);
}
