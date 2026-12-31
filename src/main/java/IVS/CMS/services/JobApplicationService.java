package IVS.CMS.services;

import IVS.CMS.domain.JobApplication;
import IVS.CMS.services.dto.request.ReqCreateJobApplicationDTO;
import IVS.CMS.services.dto.response.PaginationResponseDTO;
import IVS.CMS.services.dto.response.JobApplicationCvDTO;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

public interface JobApplicationService {
    JobApplication create(ReqCreateJobApplicationDTO dto, MultipartFile cv);
    JobApplication getById(Long id);
    JobApplicationCvDTO getCv(Long id);
    PaginationResponseDTO getAll(String search,String status,String position,String fromDate,String toDate,int page,int size);
    JobApplication updateStatus(Long id,String status,String replyMessage);
    void delete(Long id);
    int deleteMany(List<Long> ids);
    int updateStatusMany(List<Long> ids, String status, String replyMessage);
}
