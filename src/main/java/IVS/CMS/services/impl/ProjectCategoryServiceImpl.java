package IVS.CMS.services.impl;

import IVS.CMS.audit.events.AuditLogEvent;
import IVS.CMS.domain.ProjectCategory;
import IVS.CMS.repositories.ProjectCategoryRepository;
import IVS.CMS.security.SecurityService;
import IVS.CMS.services.ProjectCategoryService;
import IVS.CMS.services.dto.request.ReqProjectCategoryDTO;
import IVS.CMS.services.dto.response.ResProjectCategoryDTO;
import IVS.CMS.services.error.BadRequestException;
import IVS.CMS.services.error.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class ProjectCategoryServiceImpl implements ProjectCategoryService {

    private static final Pattern NON_ALPHANUM = Pattern.compile("[^a-z0-9]+");
    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");

    private final ProjectCategoryRepository categoryRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public ResProjectCategoryDTO createCategory(ReqProjectCategoryDTO req) {
        String name = req.getCategoryName().trim();
        String slug = resolveSlug(req.getSlug(), name);
        if (categoryRepository.existsBySlug(slug)) {
            throw new BadRequestException("Lĩnh vực có đường dẫn (slug) '" + slug + "' đã tồn tại.");
        }

        Long currentUserId = SecurityService.getCurrentUserId().orElse(null);

        ProjectCategory category = new ProjectCategory();
        category.setCategoryName(name);
        category.setSlug(slug);
        category.setDescription(trimToNull(req.getDescription()));
        category.setDisplayOrder(req.getDisplayOrder() != null ? req.getDisplayOrder() : 0);
        category.setIsActive(req.getIsActive() == null || req.getIsActive());
        category.setCreatedAt(LocalDateTime.now());
        category.setCreatedBy(currentUserId);

        ProjectCategory saved = categoryRepository.save(category);
        int finalOrder = reorderContiguous(saved.getCategoryId(), req.getDisplayOrder());
        saved.setDisplayOrder(finalOrder);
        ResProjectCategoryDTO dto = toDTO(saved, 0L);

        Map<String, Object> responseLog = new LinkedHashMap<>();
        responseLog.put("categoryId", saved.getCategoryId());
        responseLog.put("message", "Tạo lĩnh vực dự án thành công");
        eventPublisher.publishEvent(new AuditLogEvent(
                currentUserId,
                "PROJECT_CATEGORY",
                saved.getCategoryId(),
                "CREATE",
                req,
                responseLog,
                201
        ));

        return dto;
    }

    @Override
    @Transactional
    public ResProjectCategoryDTO updateCategory(long id, ReqProjectCategoryDTO req) {
        ProjectCategory current = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lĩnh vực với ID: " + id));

        String name = req.getCategoryName().trim();
        String slug = resolveSlug(req.getSlug(), name);
        if (categoryRepository.existsBySlugForUpdate(id, slug)) {
            throw new BadRequestException("Lĩnh vực có đường dẫn (slug) '" + slug + "' đã tồn tại.");
        }

        String oldName = current.getCategoryName();
        Long currentUserId = SecurityService.getCurrentUserId().orElse(null);

        current.setCategoryName(name);
        current.setSlug(slug);
        current.setDescription(trimToNull(req.getDescription()));
        if (req.getDisplayOrder() != null) {
            current.setDisplayOrder(req.getDisplayOrder());
        }
        if (req.getIsActive() != null) {
            current.setIsActive(req.getIsActive());
        }
        current.setUpdatedAt(LocalDateTime.now());
        current.setUpdatedBy(currentUserId);

        ProjectCategory updated = categoryRepository.save(current);
        int finalOrder = reorderContiguous(
                id,
                req.getDisplayOrder() != null ? req.getDisplayOrder() : current.getDisplayOrder()
        );
        updated.setDisplayOrder(finalOrder);

        // Đồng bộ tên lĩnh vực mới sang toàn bộ dự án đang tham chiếu category_id này
        if (!name.equals(oldName)) {
            categoryRepository.syncProjectCategoryName(id, name);
        }

        long count = categoryRepository.countProjectsUsing(id);
        ResProjectCategoryDTO dto = toDTO(updated, count);

        Map<String, Object> responseLog = new LinkedHashMap<>();
        responseLog.put("categoryId", id);
        responseLog.put("message", "Cập nhật lĩnh vực dự án thành công");
        eventPublisher.publishEvent(new AuditLogEvent(
                currentUserId,
                "PROJECT_CATEGORY",
                id,
                "UPDATE",
                req,
                responseLog,
                200
        ));

        return dto;
    }

    @Override
    @Transactional(readOnly = true)
    public ResProjectCategoryDTO getCategoryById(long id) {
        ProjectCategory category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lĩnh vực với ID: " + id));
        long count = categoryRepository.countProjectsUsing(id);
        return toDTO(category, count);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResProjectCategoryDTO> getAllCategories() {
        return categoryRepository.findAllWithCount(false);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResProjectCategoryDTO> getPublicCategories() {
        return categoryRepository.findAllWithCount(true);
    }

    @Override
    @Transactional
    public void deleteCategory(long id) {
        ProjectCategory category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lĩnh vực với ID: " + id));

        long usedCount = categoryRepository.countProjectsUsing(id);
        if (usedCount > 0) {
            throw new BadRequestException(
                    "Không thể xóa lĩnh vực '" + category.getCategoryName()
                            + "' vì đang có " + usedCount + " dự án sử dụng."
            );
        }

        categoryRepository.delete(id);
        compactOrdersAfterDelete();

        Long currentUserId = SecurityService.getCurrentUserId().orElse(null);
        Map<String, Object> reqLog = new LinkedHashMap<>();
        reqLog.put("categoryId", id);
        reqLog.put("categoryName", category.getCategoryName());

        Map<String, Object> responseLog = new LinkedHashMap<>();
        responseLog.put("categoryId", id);
        responseLog.put("message", "Xóa lĩnh vực dự án thành công");

        eventPublisher.publishEvent(new AuditLogEvent(
                currentUserId,
                "PROJECT_CATEGORY",
                id,
                "DELETE",
                reqLog,
                responseLog,
                200
        ));
    }

    // Sắp xếp lại toàn bộ thứ tự thành dãy liền mạch 1..N (không trùng, không có khoảng trống)
    private int reorderContiguous(long targetId, Integer requestedOrder) {
        List<Long> ids = new ArrayList<>(categoryRepository.findAllIdsOrdered());
        ids.remove(targetId);

        int maxIndex = ids.size();
        int targetIndex = (requestedOrder == null || requestedOrder <= 0)
                ? maxIndex
                : Math.min(requestedOrder - 1, maxIndex);
        ids.add(targetIndex, targetId);

        for (int i = 0; i < ids.size(); i++) {
            categoryRepository.updateDisplayOrder(ids.get(i), i + 1);
        }
        return targetIndex + 1;
    }

    private void compactOrdersAfterDelete() {
        List<Long> ids = categoryRepository.findAllIdsOrdered();
        for (int i = 0; i < ids.size(); i++) {
            categoryRepository.updateDisplayOrder(ids.get(i), i + 1);
        }
    }

    private ResProjectCategoryDTO toDTO(ProjectCategory c, long projectCount) {
        ResProjectCategoryDTO dto = new ResProjectCategoryDTO();
        dto.setCategoryId(c.getCategoryId());
        dto.setCategoryName(c.getCategoryName());
        dto.setSlug(c.getSlug());
        dto.setDescription(c.getDescription());
        dto.setDisplayOrder(c.getDisplayOrder());
        dto.setIsActive(c.getIsActive());
        dto.setProjectCount(projectCount);
        dto.setCreatedAt(c.getCreatedAt());
        dto.setCreatedBy(c.getCreatedBy());
        dto.setUpdatedAt(c.getUpdatedAt());
        dto.setUpdatedBy(c.getUpdatedBy());
        return dto;
    }

    private String resolveSlug(String rawSlug, String name) {
        String source = (rawSlug != null && !rawSlug.trim().isEmpty()) ? rawSlug : name;
        String normalized = slugify(source);
        if (normalized.isEmpty()) {
            throw new BadRequestException("Slug lĩnh vực không hợp lệ.");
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

    private String trimToNull(String val) {
        if (val == null) {
            return null;
        }
        String trimmed = val.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
