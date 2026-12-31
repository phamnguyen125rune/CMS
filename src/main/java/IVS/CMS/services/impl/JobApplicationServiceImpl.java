package IVS.CMS.services.impl;

import IVS.CMS.domain.JobApplication;
import IVS.CMS.repositories.JobApplicationRepository;
import IVS.CMS.services.FileUploadService;
import IVS.CMS.services.JobApplicationService;
import IVS.CMS.services.dto.request.ReqCreateJobApplicationDTO;
import IVS.CMS.services.dto.response.PaginationResponseDTO;
import IVS.CMS.services.dto.response.JobApplicationCvDTO;
import IVS.CMS.services.error.BadRequestException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.URI;
import java.time.Duration;
import java.util.Locale;
import java.util.List;

@Service
public class JobApplicationServiceImpl implements JobApplicationService {
    private final JobApplicationRepository repository;
    private final FileUploadService upload;
    private final HttpClient httpClient;

    public JobApplicationServiceImpl(JobApplicationRepository repository, FileUploadService upload) {
        this.repository = repository;
        this.upload = upload;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    @Override
    public JobApplication create(ReqCreateJobApplicationDTO dto, MultipartFile cv) {
        if (dto.getConsentAccepted() == null || !dto.getConsentAccepted())
            throw new BadRequestException("Bạn cần đồng ý xử lý thông tin cá nhân");
        String cvUrl = upload.uploadCv(cv);
        JobApplication a = new JobApplication();
        a.setFullName(dto.getFullName());
        a.setEmail(dto.getEmail());
        a.setPhoneNumber(dto.getPhoneNumber());
        a.setPosition(dto.getPosition());
        a.setPortfolioUrl(dto.getPortfolioUrl());
        a.setExpectedSalary(dto.getExpectedSalary());
        a.setCvUrl(cvUrl);
        a.setCvFileName(cv.getOriginalFilename());
        a.setNote(dto.getNote());
        a.setConsentAccepted(true);
        a.setStatus("new");
        return repository.save(a);
    }

    @Override
    public JobApplication getById(Long id) {
        JobApplication a = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn ứng tuyển"));
        if ("new".equalsIgnoreCase(a.getStatus())) {
            updateStatusMany(List.of(id), "read", a.getReplyMessage());
            return repository.findById(id).orElseThrow(() -> new RuntimeException("Không tìm thấy đơn ứng tuyển"));
        }
        return a;
    }

    @Override
    public JobApplicationCvDTO getCv(Long id) {
        JobApplication application = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn ứng tuyển"));
        String fileName = application.getCvFileName();
        String invalidMessage = "Chỉ cho phép tải xuống CV định dạng PDF (.pdf)";
        if (fileName == null || !fileName.toLowerCase(Locale.ROOT).endsWith(".pdf")
                || application.getCvUrl() == null || application.getCvUrl().isBlank()) {
            throw new BadRequestException(invalidMessage);
        }

        URI cvUri;
        try {
            cvUri = URI.create(application.getCvUrl());
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException(invalidMessage);
        }
        if (!"https".equalsIgnoreCase(cvUri.getScheme())
                || !"res.cloudinary.com".equalsIgnoreCase(cvUri.getHost())
                || (cvUri.getPort() != -1 && cvUri.getPort() != 443)
                || cvUri.getUserInfo() != null) {
            throw new BadRequestException(invalidMessage);
        }

        HttpRequest request = HttpRequest.newBuilder(cvUri)
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();
        HttpResponse<byte[]> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Tải CV bị gián đoạn", exception);
        } catch (IOException exception) {
            throw new IllegalStateException("Không thể tải CV từ kho lưu trữ", exception);
        }
        byte[] content = response.body();
        if (response.statusCode() < 200 || response.statusCode() >= 300
                || !CvPdfValidator.containsPdfHeader(content)) {
            throw new BadRequestException(invalidMessage);
        }
        return new JobApplicationCvDTO(content, fileName);
    }

    @Override
    public PaginationResponseDTO getAll(String search, String status, String position, String fromDate, String toDate,
            int page, int size) {
        int safeSize = Math.max(1, size);
        int safePage = Math.max(1, page);
        List<JobApplication> list = repository.findAll(search, status, position, fromDate, toDate, safePage, safeSize);
        long total = repository.count(search, status, position, fromDate, toDate);
        PaginationResponseDTO.Meta meta = new PaginationResponseDTO.Meta(safePage, safeSize,
                (int) Math.ceil((double) total / safeSize), total);
        PaginationResponseDTO r = new PaginationResponseDTO();
        r.setMeta(meta);
        r.setResult(list);
        return r;
    }

    @Override
    @Transactional
    public int deleteMany(List<Long> ids) {
        return repository.deleteByIds(ids.stream().distinct().toList());
    }

    @Override
    @Transactional
    public int updateStatusMany(List<Long> ids, String status, String replyMessage) {
        String normalized = status == null ? "" : status.trim().toLowerCase();
        if (!List.of("new", "read", "replied").contains(normalized))
            throw new BadRequestException("Trạng thái không hợp lệ");
        return repository.updateStatusByIds(ids.stream().distinct().toList(), normalized, replyMessage);
    }
}
