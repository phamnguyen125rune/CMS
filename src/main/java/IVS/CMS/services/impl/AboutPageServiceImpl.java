package IVS.CMS.services.impl;

import IVS.CMS.audit.events.AuditLogEvent;
import IVS.CMS.domain.AboutPage;
import IVS.CMS.repositories.AboutPageRepository;
import IVS.CMS.services.AboutPageService;
import IVS.CMS.services.dto.request.ReqUpdateAboutPageDTO;
import IVS.CMS.services.error.BadRequestException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.util.Iterator;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AboutPageServiceImpl implements AboutPageService {

    private final AboutPageRepository repository;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    public AboutPage getAboutPage(boolean publicOnly) {
        AboutPage page = repository.findFirst().orElseGet(AboutPage::new);
        if (!publicOnly || page.getContentJson() == null || page.getContentJson().isBlank()) {
            return page;
        }
        try {
            JsonNode root = objectMapper.readTree(page.getContentJson());
            if (root instanceof ObjectNode obj) {
                filterActiveItems(obj, "values");
                filterActiveItems(obj, "timeline");
                filterActiveItems(obj, "team");
                page.setContentJson(objectMapper.writeValueAsString(obj));
            }
        } catch (Exception e) {
            log.warn("Failed to filter public about_page JSON: {}", e.getMessage());
        }
        return page;
    }

    @Override
    public AboutPage saveOrUpdate(ReqUpdateAboutPageDTO dto, Long userId) {
        JsonNode root;
        try {
            root = objectMapper.readTree(dto.getContentJson());
        } catch (Exception e) {
            throw new BadRequestException("Dữ liệu JSON trang Giới thiệu không hợp lệ");
        }
        if (!root.isObject()) {
            throw new BadRequestException("Dữ liệu trang Giới thiệu phải là JSON object");
        }

        validateUrlsRecursively(root);
        String normalizedJson;
        try {
            normalizedJson = objectMapper.writeValueAsString(root);
        } catch (Exception e) {
            throw new BadRequestException("Không thể lưu dữ liệu JSON trang Giới thiệu");
        }

        Optional<AboutPage> opt = repository.findFirst();
        AboutPage saved;
        String action;
        if (opt.isPresent()) {
            AboutPage existing = opt.get();
            existing.setContentJson(normalizedJson);
            existing.setUpdatedBy(userId);
            saved = repository.update(existing);
            action = "UPDATE";
        } else {
            AboutPage created = new AboutPage();
            created.setContentJson(normalizedJson);
            created.setCreatedBy(userId);
            saved = repository.save(created);
            action = "CREATE";
        }

        try {
            eventPublisher.publishEvent(new AuditLogEvent(
                    userId, "ABOUT_PAGE", saved.getAboutId() != null ? saved.getAboutId() : 0L,
                    action, dto, saved, 200));
        } catch (Exception e) {
            log.warn("Failed to publish audit log for ABOUT_PAGE: {}", e.getMessage());
        }

        return saved;
    }

    private void filterActiveItems(ObjectNode root, String fieldName) {
        JsonNode node = root.get(fieldName);
        if (node instanceof ArrayNode array) {
            ArrayNode activeOnly = objectMapper.createArrayNode();
            for (JsonNode item : array) {
                if (!item.has("isActive") || item.get("isActive").asBoolean(true)) {
                    activeOnly.add(item);
                }
            }
            root.set(fieldName, activeOnly);
        }
    }

    private void validateUrlsRecursively(JsonNode node) {
        if (node.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                String key = entry.getKey().toLowerCase();
                JsonNode val = entry.getValue();
                if (val.isTextual() && (key.endsWith("url") || key.endsWith("link"))) {
                    String text = val.asText().trim();
                    if (!text.isEmpty()) {
                        String lower = text.toLowerCase();
                        boolean safe = (lower.startsWith("/") && !lower.startsWith("//"))
                                || lower.startsWith("https://")
                                || lower.startsWith("http://");
                        if (!safe) {
                            throw new BadRequestException("Đường dẫn không hợp lệ: " + text);
                        }
                    }
                } else {
                    validateUrlsRecursively(val);
                }
            }
        } else if (node.isArray()) {
            for (JsonNode item : node) {
                validateUrlsRecursively(item);
            }
        }
    }
}
