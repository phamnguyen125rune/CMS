package IVS.CMS.services.impl;

import IVS.CMS.domain.JobApplication;
import IVS.CMS.repositories.JobApplicationRepository;
import IVS.CMS.services.FileUploadService;
import IVS.CMS.services.JobApplicationService;
import IVS.CMS.services.dto.request.ReqCreateJobApplicationDTO;
import IVS.CMS.services.dto.response.PaginationResponseDTO;
import IVS.CMS.services.error.BadRequestException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

@Service
public class JobApplicationServiceImpl implements JobApplicationService {
    private final JobApplicationRepository repository; private final FileUploadService upload;
    public JobApplicationServiceImpl(JobApplicationRepository repository,FileUploadService upload){this.repository=repository;this.upload=upload;}
    @Override public JobApplication create(ReqCreateJobApplicationDTO dto,MultipartFile cv){
        if(dto.getConsentAccepted()==null||!dto.getConsentAccepted())throw new BadRequestException("Bạn cần đồng ý xử lý thông tin cá nhân");
        String cvUrl=upload.uploadCv(cv);
        JobApplication a=new JobApplication();
        a.setFullName(dto.getFullName());a.setEmail(dto.getEmail());a.setPhoneNumber(dto.getPhoneNumber());a.setPosition(dto.getPosition());
        a.setPortfolioUrl(dto.getPortfolioUrl());a.setExpectedSalary(dto.getExpectedSalary());a.setCvUrl(cvUrl);a.setCvFileName(cv.getOriginalFilename());
        a.setNote(dto.getNote());a.setConsentAccepted(true);a.setStatus("new");
        return repository.save(a);
    }
    @Override public JobApplication getById(Long id){JobApplication a=repository.findById(id).orElseThrow(()->new RuntimeException("Không tìm thấy đơn ứng tuyển"));if("new".equalsIgnoreCase(a.getStatus())){repository.updateStatus(id,"read",a.getReplyMessage());a.setStatus("read");}return a;}
    @Override public PaginationResponseDTO getAll(String search,String status,String position,String fromDate,String toDate,int page,int size){int safeSize=Math.max(1,size);int safePage=Math.max(1,page);List<JobApplication> list=repository.findAll(search,status,position,fromDate,toDate,safePage,safeSize);long total=repository.count(search,status,position,fromDate,toDate);PaginationResponseDTO.Meta meta=new PaginationResponseDTO.Meta(safePage,safeSize,(int)Math.ceil((double)total/safeSize),total);PaginationResponseDTO r=new PaginationResponseDTO();r.setMeta(meta);r.setResult(list);return r;}
    @Override public JobApplication updateStatus(Long id,String status,String replyMessage){String s=status==null?"":status.toLowerCase();if(!List.of("new","read","replied").contains(s))throw new BadRequestException("Trạng thái không hợp lệ");repository.findById(id).orElseThrow(()->new RuntimeException("Không tìm thấy đơn ứng tuyển"));repository.updateStatus(id,s,replyMessage);return repository.findById(id).orElseThrow();}
    @Override public void delete(Long id){repository.findById(id).orElseThrow(()->new RuntimeException("Không tìm thấy đơn ứng tuyển"));repository.deleteById(id);}
}
