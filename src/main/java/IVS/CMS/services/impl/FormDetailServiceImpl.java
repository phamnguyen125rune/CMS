package IVS.CMS.services.impl;

import IVS.CMS.config.PaginationConfig;
import IVS.CMS.domain.FormDetail;
import IVS.CMS.domain.PageQuery;
import IVS.CMS.services.dto.request.ReqCreateFormDetailDTO;
import IVS.CMS.services.dto.response.PaginationResponseDTO;
import IVS.CMS.repositories.FormDetailRepository;
import IVS.CMS.services.FileUploadService;
import IVS.CMS.services.FormDetailService;
import IVS.CMS.services.GmailService;
import com.google.api.services.gmail.model.Message;
import jakarta.mail.internet.MimeMessage;
import IVS.CMS.services.error.BadRequestException;
import org.springframework.web.multipart.MultipartFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class FormDetailServiceImpl implements FormDetailService {

    private static final Logger log = LoggerFactory.getLogger(FormDetailServiceImpl.class);

    private final FormDetailRepository formDetailRepository;
    private final GmailService gmailService;
    private final FileUploadService fileUploadService;
    private final PaginationConfig paginationConfig;

    public FormDetailServiceImpl(
            FormDetailRepository formDetailRepository,
            GmailService gmailService,
            FileUploadService fileUploadService,
            PaginationConfig paginationConfig) {
        this.formDetailRepository = formDetailRepository;
        this.gmailService = gmailService;
        this.fileUploadService = fileUploadService;
        this.paginationConfig = paginationConfig;
    }

    @Override
    public FormDetail createFormDetail(ReqCreateFormDetailDTO dto) {
        FormDetail formDetail = new FormDetail();
        formDetail.setFullName(dto.getFullName());
        formDetail.setEmail(dto.getEmail());
        formDetail.setPhoneNumber(dto.getPhoneNumber());
        formDetail.setCompany(dto.getCompany());
        formDetail.setFormCategoryId(dto.getFormCategoryId());
        formDetail.setMessage(dto.getMessage());
        formDetail.setStatus("new");

        return formDetailRepository.save(formDetail);
    }

    @Override
    public FormDetail getFormDetailById(Long id) {
        FormDetail formDetail = formDetailRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy Form với ID: " + id));

        // Tự động chuyển status khi nhân viên click xem chi tiết form
        if ("new".equalsIgnoreCase(formDetail.getStatus())) {
            formDetailRepository.updateStatus(id, "read", null);
            formDetail.setStatus("read");
            formDetail.setRepliedAt(null);
        }

        return formDetail;
    }

    @Override
    public PaginationResponseDTO getAllFormDetails(String search, String status, int page, int size) {
        PageQuery pagination = PageQuery.of(page, size, paginationConfig);
        List<FormDetail> list = formDetailRepository.findAll(search, status, pagination.page(), pagination.size());
        long totalElements = formDetailRepository.count(search, status);

        PaginationResponseDTO.Meta meta = new PaginationResponseDTO.Meta();
        meta.setPage(pagination.page());
        meta.setPageSize(pagination.size());
        meta.setPages(pagination.totalPages(totalElements));
        meta.setTotal(totalElements);

        PaginationResponseDTO response = new PaginationResponseDTO();
        response.setMeta(meta);
        response.setResult(list);

        return response;
    }

    @Override
    public FormDetail updateFormDetailStatus(Long id, String status, MultipartFile replyImage) {
        String normalizedStatus = status == null ? "" : status.trim().toLowerCase();
        if (!List.of("new", "read", "replied").contains(normalizedStatus)) {
            throw new BadRequestException("Trạng thái phải là new, read hoặc replied");
        }
        if (replyImage != null && !replyImage.isEmpty() && !"replied".equals(normalizedStatus)) {
            throw new BadRequestException("Chỉ có thể đính kèm ảnh khi chuyển sang trạng thái replied");
        }

        formDetailRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy Form với ID: " + id));

        String replyImageUrl = replyImage != null && !replyImage.isEmpty()
                ? fileUploadService.uploadReplyImage(replyImage)
                : null;
        formDetailRepository.updateStatus(id, normalizedStatus, replyImageUrl);
        return formDetailRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy Form với ID: " + id));
    }

    @Override
    public void deleteFormDetail(Long id) {
        deleteFormDetails(List.of(id));
    }

    @Override
    @Transactional
    public int deleteFormDetails(List<Long> ids) {
        List<Long> distinctIds = ids.stream().distinct().toList();
        return formDetailRepository.deleteByIds(distinctIds);
    }

    @Override
    @Transactional
    public int updateFormDetailStatuses(List<Long> ids, String status) {
        String normalizedStatus = status == null ? "" : status.trim().toLowerCase();
        if (!List.of("new", "read", "replied").contains(normalizedStatus)) {
            throw new BadRequestException("Trạng thái phải là new, read hoặc replied");
        }
        List<Long> distinctIds = ids.stream().distinct().toList();
        return formDetailRepository.updateStatusByIds(distinctIds, normalizedStatus);
    }

    @Override
    public void syncEmailsFromGmail() {
        try {
            // Lấy danh sách email trong hộp thư đến (INBOX)
            List<Message> messages = gmailService.fetchInboxMessages("label:INBOX");

            for (Message msgSummary : messages) {
                String msgId = msgSummary.getId();
                String threadId = msgSummary.getThreadId();

                // Bỏ qua nếu email đã tồn tại trong database
                if (formDetailRepository.existsByGmailMessageId(msgId)) {
                    continue;
                }

                // Lấy chi tiết email và bóc tách nội dung
                MimeMessage mimeMessage = gmailService.getMimeMessage(msgId);
                String from = mimeMessage.getHeader("From", null);
                String subject = mimeMessage.getSubject();
                String content = gmailService.getTextFromMimeMessage(mimeMessage);

                // Tách Tên và Email từ header "From"
                String senderEmail = from;
                String senderName = from;
                if (from != null && from.contains("<") && from.contains(">")) {
                    senderName = from.substring(0, from.indexOf("<")).trim().replace("\"", "");
                    senderEmail = from.substring(from.indexOf("<") + 1, from.indexOf(">")).trim();
                }

                // Lưu vào form_details
                FormDetail form = new FormDetail();
                form.setFullName(senderName != null && !senderName.isBlank() ? senderName : "Khách hàng Gmail");
                form.setEmail(senderEmail);
                form.setPhoneNumber("N/A");
                form.setCompany("N/A");
                form.setFormCategoryId(1L);
                form.setMessage(content != null && !content.isBlank() ? content : (subject != null ? subject : "Không có nội dung"));
                form.setStatus("new");
                form.setGmailMessageId(msgId);
                form.setGmailThreadId(threadId);

                formDetailRepository.save(form);
            }
        } catch (Exception e) {
            log.error("Failed to sync emails from Gmail: {}", e.getMessage(), e);
        }
    }
}