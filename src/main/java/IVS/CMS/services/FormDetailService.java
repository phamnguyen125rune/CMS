package IVS.CMS.services;

import IVS.CMS.domain.FormDetail;
import IVS.CMS.services.dto.request.ReqCreateFormDetailDTO;
import IVS.CMS.services.dto.response.PaginationResponseDTO;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

public interface FormDetailService {
    FormDetail createFormDetail(ReqCreateFormDetailDTO dto);
    FormDetail getFormDetailById(Long id);
    PaginationResponseDTO getAllFormDetails(String search, String status, int page, int size);
    void deleteFormDetail(Long id);
    int deleteFormDetails(List<Long> ids);
    FormDetail updateFormDetailStatus(Long id, String status, MultipartFile replyImage);
    int updateFormDetailStatuses(List<Long> ids, String status);
    void syncEmailsFromGmail();
}