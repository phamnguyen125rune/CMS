package IVS.CMS.services.impl;

import IVS.CMS.domain.JobApplicationCategory;
import IVS.CMS.repositories.JobApplicationCategoryRepository;
import IVS.CMS.services.JobApplicationCategoryService;
import IVS.CMS.services.dto.request.ReqJobApplicationCategoryDTO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class JobApplicationCategoryServiceImpl implements JobApplicationCategoryService {
    private final JobApplicationCategoryRepository repository;
    public JobApplicationCategoryServiceImpl(JobApplicationCategoryRepository repository){this.repository=repository;}
    @Override public JobApplicationCategory create(ReqJobApplicationCategoryDTO dto){JobApplicationCategory c=new JobApplicationCategory();c.setCategoryName(dto.getCategoryName());return repository.save(c);}
    @Override public JobApplicationCategory update(Long id, ReqJobApplicationCategoryDTO dto){JobApplicationCategory c=getById(id);c.setCategoryName(dto.getCategoryName());return repository.update(c);}
    @Override public JobApplicationCategory getById(Long id){return repository.findById(id).orElseThrow(()->new RuntimeException("Không tìm thấy danh mục ứng tuyển")); }
    @Override public List<JobApplicationCategory> getAll(){return repository.findAll();}
    @Override public void delete(Long id){deleteMany(List.of(id));}
    @Override @Transactional public int deleteMany(List<Long> ids){return repository.deleteByIds(ids.stream().distinct().toList());}
}
