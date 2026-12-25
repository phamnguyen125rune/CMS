package IVS.CMS.services.impl;

import IVS.CMS.domain.LegalPage;
import IVS.CMS.repositories.LegalPageRepository;
import IVS.CMS.services.LegalPageService;
import IVS.CMS.services.dto.request.ReqUpdateLegalPageDTO;
import IVS.CMS.services.error.BadRequestException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Iterator;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class LegalPageServiceImpl implements LegalPageService {
    private final LegalPageRepository repository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public LegalPage getPage(String pageKey) {
        String key = validatePageKey(pageKey);
        return repository.findPage(key).orElseGet(() -> {
            LegalPage page = new LegalPage();
            page.setPageKey(key);
            return page;
        });
    }

    @Override
    @Transactional
    public LegalPage savePage(String pageKey, ReqUpdateLegalPageDTO request, Long userId) {
        String key = validatePageKey(pageKey);
        JsonNode root;
        try {
            root = objectMapper.readTree(request.getContentJson());
        } catch (Exception exception) {
            throw new BadRequestException("Dữ liệu JSON trang pháp lý không hợp lệ");
        }
        if (!(root instanceof ObjectNode document)) {
            throw new BadRequestException("Dữ liệu trang pháp lý phải là JSON object");
        }

        JsonNode kind = document.get("kind");
        if (kind != null && !key.equals(kind.asText())) {
            throw new BadRequestException("Loại trang trong nội dung không khớp với pageKey");
        }
        document.put("kind", key);
        validateUrlsRecursively(document);

        LegalPage page = repository.findPage(key).orElseGet(LegalPage::new);
        page.setPageKey(key);
        try {
            page.setContentJson(objectMapper.writeValueAsString(document));
        } catch (Exception exception) {
            throw new BadRequestException("Không thể lưu dữ liệu JSON trang pháp lý");
        }

        if (page.getPageId() == null) {
            page.setCreatedBy(userId);
            return repository.insert(page);
        }
        page.setUpdatedBy(userId);
        return repository.update(page);
    }

    private String validatePageKey(String pageKey) {
        if (!"privacy".equals(pageKey) && !"terms".equals(pageKey)) {
            throw new BadRequestException("pageKey chỉ nhận giá trị 'privacy' hoặc 'terms'");
        }
        return pageKey;
    }

    private void validateUrlsRecursively(JsonNode node) {
        if (node.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                JsonNode value = entry.getValue();
                String key = entry.getKey().toLowerCase();
                if (value.isTextual() && (key.endsWith("url") || key.endsWith("link"))) {
                    String text = value.asText().trim();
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
                    validateUrlsRecursively(value);
                }
            }
        } else if (node.isArray()) {
            for (JsonNode item : node) {
                validateUrlsRecursively(item);
            }
        }
    }
}
