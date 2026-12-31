package IVS.CMS.repositories;

import IVS.CMS.domain.JobApplication;
import java.util.List;
import java.util.Optional;

public interface JobApplicationRepository {
    JobApplication save(JobApplication application);
    Optional<JobApplication> findById(Long id);
    List<JobApplication> findAll(String search,String status,String position,String fromDate,String toDate,int page,int size);
    long count(String search,String status,String position,String fromDate,String toDate);
    void updateStatus(Long id,String status,String replyMessage);
    void deleteById(Long id);
    int updateStatusByIds(List<Long> ids, String status, String replyMessage);
    int deleteByIds(List<Long> ids);
}
