package IVS.CMS.services.impl;

import IVS.CMS.audit.events.AuditLogEvent;
import IVS.CMS.config.PaginationConfig;
import IVS.CMS.domain.PageQuery;
import IVS.CMS.domain.Project;
import IVS.CMS.domain.ProjectCategory;
import IVS.CMS.repositories.ProjectCategoryRepository;
import IVS.CMS.repositories.ProjectRepository;
import IVS.CMS.security.SecurityService;
import IVS.CMS.services.ProjectService;
import IVS.CMS.services.dto.request.ReqProjectCreateDTO;
import IVS.CMS.services.dto.request.ReqProjectFilterDTO;
import IVS.CMS.services.dto.request.ReqProjectStatusDTO;
import IVS.CMS.services.dto.request.ReqProjectUpdateDTO;
import IVS.CMS.services.dto.response.ResProjectDTO;
import IVS.CMS.services.dto.response.ResProjectListDTO;
import IVS.CMS.services.dto.response.ResultPaginationDTO;
import IVS.CMS.services.error.BadRequestException;
import IVS.CMS.services.error.ResourceNotFoundException;
import IVS.CMS.services.mapper.ProjectMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class ProjectServiceImpl implements ProjectService {

    private static final Pattern NON_ALPHANUM = Pattern.compile("[^a-z0-9]+");
    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");

    private final ProjectRepository projectRepository;
    private final ProjectCategoryRepository categoryRepository;
    private final ProjectMapper projectMapper;
    private final PaginationConfig paginationConfig;
    private final ApplicationEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public ResProjectDTO createProject(ReqProjectCreateDTO req) {
        String slug = resolveSlug(req.getSlug(), req.getTitle());
        if (projectRepository.existsBySlug(slug)) {
            throw new BadRequestException("Đường dẫn (slug) '" + slug + "' đã tồn tại.");
        }

        String heroImageUrl = validateSafeUrl(req.getHeroImageUrl(), "Đường dẫn ảnh đại diện");
        String contentJson = validateJson(req.getContentJson());
        Long currentUserId = SecurityService.getCurrentUserId().orElse(null);

        Project project = projectMapper.reqCreateToProject(req, slug, heroImageUrl, contentJson);
        resolveCategory(project, req.getCategoryId(), req.getCategory());
        project.setCreatedAt(LocalDateTime.now());
        project.setCreatedBy(currentUserId);

        Project saved = projectRepository.save(project);
        ResProjectDTO resDTO = projectMapper.projectToResProjectDTO(saved);

        Map<String, Object> responseLog = new LinkedHashMap<>();
        responseLog.put("projectId", saved.getProjectId());
        responseLog.put("message", "Tạo dự án thành công");
        eventPublisher.publishEvent(new AuditLogEvent(
                currentUserId,
                "PROJECT",
                saved.getProjectId(),
                "CREATE",
                req,
                responseLog,
                201
        ));

        return resDTO;
    }

    @Override
    @Transactional
    public ResProjectDTO updateProject(long id, ReqProjectUpdateDTO req) {
        Project current = projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy dự án với ID: " + id));

        String slug = resolveSlug(req.getSlug(), req.getTitle());
        if (projectRepository.existsBySlugForUpdate(id, slug)) {
            throw new BadRequestException("Đường dẫn (slug) '" + slug + "' đã tồn tại.");
        }

        String heroImageUrl = validateSafeUrl(req.getHeroImageUrl(), "Đường dẫn ảnh đại diện");
        String contentJson = validateJson(req.getContentJson());
        Long currentUserId = SecurityService.getCurrentUserId().orElse(null);

        projectMapper.applyUpdate(current, req, slug, heroImageUrl, contentJson);
        resolveCategory(current, req.getCategoryId(), req.getCategory());
        current.setUpdatedAt(LocalDateTime.now());
        current.setUpdatedBy(currentUserId);

        Project updated = projectRepository.save(current);
        ResProjectDTO resDTO = projectMapper.projectToResProjectDTO(updated);

        Map<String, Object> responseLog = new LinkedHashMap<>();
        responseLog.put("projectId", id);
        responseLog.put("message", "Cập nhật dự án thành công");
        eventPublisher.publishEvent(new AuditLogEvent(
                currentUserId,
                "PROJECT",
                id,
                "UPDATE",
                req,
                responseLog,
                200
        ));

        return resDTO;
    }

    @Override
    @Transactional(readOnly = true)
    public ResProjectDTO getProjectById(long id) {
        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy dự án với ID: " + id));
        return projectMapper.projectToResProjectDTO(project);
    }

    @Override
    @Transactional(readOnly = true)
    public ResultPaginationDTO getAllProjects(ReqProjectFilterDTO filter, int page, int pageSize) {
        PageQuery pagination = PageQuery.of(page, pageSize, paginationConfig);
        long total = projectRepository.count(filter);

        List<ResProjectListDTO> list;
        if (total == 0) {
            list = Collections.emptyList();
        } else {
            list = projectRepository.findAll(filter, pagination.size(), pagination.offset());
        }

        ResultPaginationDTO.Meta meta = new ResultPaginationDTO.Meta();
        meta.setPage(pagination.page());
        meta.setPageSize(pagination.size());
        meta.setPages(pagination.totalPages(total));
        meta.setTotal(total);

        ResultPaginationDTO res = new ResultPaginationDTO();
        res.setMeta(meta);
        res.setResult(list);
        return res;
    }

    @Override
    @Transactional(readOnly = true)
    public ResultPaginationDTO getPublicProjects(ReqProjectFilterDTO filter, int page, int pageSize) {
        ReqProjectFilterDTO publicFilter = new ReqProjectFilterDTO();
        if (filter != null) {
            publicFilter.setSearch(filter.getSearch());
            publicFilter.setCategory(filter.getCategory());
            publicFilter.setIsFeatured(filter.getIsFeatured());
        }
        publicFilter.setIsActive(true);
        return getAllProjects(publicFilter, page, pageSize);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> getPublicCategories() {
        return categoryRepository.findAllWithCount(true).stream()
                .filter(c -> c.getProjectCount() != null && c.getProjectCount() > 0)
                .map(c -> c.getCategoryName())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> getAllCategories() {
        return categoryRepository.findAllWithCount(false).stream()
                .map(c -> c.getCategoryName())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ResProjectDTO getPublicProjectDetail(String identifier) {
        Project project = resolvePublicProject(identifier)
                .orElseThrow(() -> new ResourceNotFoundException("Dự án không tồn tại hoặc đã bị ẩn."));
        return projectMapper.projectToResProjectDTO(project);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResProjectListDTO> getRelatedProjects(String identifier, int limit) {
        Project project = resolvePublicProject(identifier)
                .orElseThrow(() -> new ResourceNotFoundException("Dự án không tồn tại hoặc đã bị ẩn."));
        int safeLimit = Math.max(1, Math.min(12, limit));
        return projectRepository.findRelatedActive(project.getProjectId(), project.getCategory(), safeLimit);
    }

    @Override
    @Transactional
    public void updateFlags(long id, ReqProjectStatusDTO req) {
        if (req == null || (req.getIsActive() == null && req.getIsFeatured() == null && req.getDisplayOrder() == null)) {
            throw new BadRequestException("Cần cung cấp ít nhất một thuộc tính cần cập nhật.");
        }

        Long currentUserId = SecurityService.getCurrentUserId().orElse(null);
        int affected = projectRepository.updateFlags(
                id,
                req.getIsActive(),
                req.getIsFeatured(),
                req.getDisplayOrder(),
                currentUserId
        );
        if (affected == 0) {
            throw new ResourceNotFoundException("Không tìm thấy dự án với ID: " + id);
        }

        Map<String, Object> responseLog = new LinkedHashMap<>();
        responseLog.put("projectId", id);
        responseLog.put("message", "Cập nhật trạng thái dự án thành công");
        eventPublisher.publishEvent(new AuditLogEvent(
                currentUserId,
                "PROJECT",
                id,
                "UPDATE_STATUS",
                req,
                responseLog,
                200
        ));
    }

    @Override
    @Transactional
    public void deleteProject(long id) {
        String title = projectRepository.findTitleById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy dự án với ID: " + id));
        projectRepository.delete(id);

        Long currentUserId = SecurityService.getCurrentUserId().orElse(null);
        Map<String, Object> reqLog = new LinkedHashMap<>();
        reqLog.put("projectId", id);
        reqLog.put("title", title);

        Map<String, Object> responseLog = new LinkedHashMap<>();
        responseLog.put("projectId", id);
        responseLog.put("message", "Xóa dự án thành công");

        eventPublisher.publishEvent(new AuditLogEvent(
                currentUserId,
                "PROJECT",
                id,
                "DELETE",
                reqLog,
                responseLog,
                200
        ));
    }

    private void resolveCategory(Project project, Long categoryId, String categoryName) {
        if (categoryId != null && categoryId > 0) {
            ProjectCategory cat = categoryRepository.findById(categoryId)
                    .orElseThrow(() -> new BadRequestException("Không tìm thấy lĩnh vực với ID: " + categoryId));
            project.setCategoryId(cat.getCategoryId());
            project.setCategory(cat.getCategoryName());
            return;
        }
        String cleanName = categoryName != null ? categoryName.trim() : "";
        if (cleanName.isEmpty()) {
            throw new BadRequestException("Vui lòng chọn lĩnh vực cho dự án.");
        }
        Optional<ProjectCategory> matched = categoryRepository.findByNameIgnoreCase(cleanName);
        if (matched.isPresent()) {
            project.setCategoryId(matched.get().getCategoryId());
            project.setCategory(matched.get().getCategoryName());
        } else {
            project.setCategoryId(null);
            project.setCategory(cleanName);
        }
    }

    private Optional<Project> resolvePublicProject(String identifier) {
        if (identifier == null || identifier.trim().isEmpty()) {
            return Optional.empty();
        }
        String clean = identifier.trim();
        Optional<Project> bySlug = projectRepository.findActiveBySlug(clean);
        if (bySlug.isPresent()) {
            return bySlug;
        }
        try {
            long id = Long.parseLong(clean);
            return projectRepository.findActiveById(id);
        } catch (NumberFormatException ignored) {
            return Optional.empty();
        }
    }

    private String resolveSlug(String rawSlug, String title) {
        String source = (rawSlug != null && !rawSlug.trim().isEmpty()) ? rawSlug : title;
        String normalized = slugify(source);
        if (normalized.isEmpty()) {
            throw new BadRequestException("Slug dự án không hợp lệ.");
        }
        return normalized;
    }

    private String slugify(String input) {
        if (input == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(input, Normalizer.Form.NFD);
        String stripped = COMBINING_MARKS.matcher(decomposed).replaceAll("")
                .replace('đ', 'd')
                .replace('Đ', 'd')
                .toLowerCase(Locale.ROOT);
        return NON_ALPHANUM.matcher(stripped).replaceAll("-").replaceAll("^-+|-+$", "");
    }

    private String validateSafeUrl(String rawUrl, String fieldLabel) {
        if (rawUrl == null || rawUrl.trim().isEmpty()) {
            return null;
        }
        String clean = rawUrl.trim();
        String lower = clean.toLowerCase(Locale.ROOT);
        boolean safe = lower.startsWith("https://")
                || lower.startsWith("http://")
                || (lower.startsWith("/") && !lower.startsWith("//"));
        if (!safe) {
            throw new BadRequestException(fieldLabel + " không hợp lệ (chỉ hỗ trợ http://, https:// hoặc đường dẫn /...).");
        }
        return clean;
    }

    private String validateJson(String rawJson) {
        if (rawJson == null || rawJson.trim().isEmpty()) {
            return null;
        }
        String clean = rawJson.trim();
        try {
            objectMapper.readTree(clean);
            return clean;
        } catch (Exception e) {
            throw new BadRequestException("Nội dung contentJson không đúng định dạng JSON.");
        }
    }
}
