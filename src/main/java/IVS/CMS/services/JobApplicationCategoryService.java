package IVS.CMS.services;

import IVS.CMS.domain.JobApplicationCategory;
import IVS.CMS.services.dto.request.ReqJobApplicationCategoryDTO;
import java.util.List;

public interface JobApplicationCategoryService {
    JobApplicationCategory create(ReqJobApplicationCategoryDTO dto);
    JobApplicationCategory update(Long id, ReqJobApplicationCategoryDTO dto);
    JobApplicationCategory getById(Long id);
    List<JobApplicationCategory> getAll();
    void delete(Long id);
    int deleteMany(List<Long> ids);
}
