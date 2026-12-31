package IVS.CMS.repositories;

import IVS.CMS.domain.JobApplicationCategory;
import java.util.List;
import java.util.Optional;

public interface JobApplicationCategoryRepository {
    JobApplicationCategory save(JobApplicationCategory category);
    JobApplicationCategory update(JobApplicationCategory category);
    Optional<JobApplicationCategory> findById(Long id);
    List<JobApplicationCategory> findAll();
    void deleteById(Long id);
    int deleteByIds(List<Long> ids);
}
