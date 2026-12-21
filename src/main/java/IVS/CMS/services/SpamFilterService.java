package IVS.CMS.services;

import java.text.Normalizer;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

import IVS.CMS.domain.BannedKeyword;
import IVS.CMS.repositories.BannedKeywordRepository;
import IVS.CMS.services.error.BadRequestException;
import jakarta.annotation.PostConstruct;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class SpamFilterService {

    private static final long RATE_LIMIT_SECONDS = 10L;
    private static final int MAX_URLS_ALLOWED = 2;
    private static final Pattern URL_PATTERN = Pattern.compile("(?i)(https?://|www\\.)\\S+");

    private final BannedKeywordRepository bannedKeywordRepository;
    private final Map<Long, Instant> lastCommentTimes = new ConcurrentHashMap<>();
    private volatile List<BannedKeyword> cachedRules = List.of();

    @PostConstruct
    public void init() {
        try {
            bannedKeywordRepository.ensureTableExists();
            reloadCache();
        } catch (Exception e) {
            log.warn("Could not initialize banned_keywords table/cache: {}", e.getMessage());
        }
    }

    public void reloadCache() {
        try {
            cachedRules = bannedKeywordRepository.findAllActive();
        } catch (Exception e) {
            log.warn("Failed to reload banned_keywords cache: {}", e.getMessage());
        }
    }

    public void checkRateLimit(Long userId) {
        Instant now = Instant.now();
        Instant previous = lastCommentTimes.get(userId);
        if (previous != null && now.isBefore(previous.plusSeconds(RATE_LIMIT_SECONDS))) {
            throw new BadRequestException("Bạn đang bình luận quá nhanh, vui lòng thử lại sau vài giây");
        }
        lastCommentTimes.put(userId, now);
    }

    public SpamCheckResult evaluate(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return new SpamCheckResult(rawText, false);
        }

        String processedText = rawText;
        boolean markAsSpam = countUrls(rawText) > MAX_URLS_ALLOWED;
        String normalizedText = normalize(rawText);
        String compactText = normalizedText.replaceAll("[^a-z0-9]", "");

        for (BannedKeyword rule : cachedRules) {
            String normKeyword = normalize(rule.getKeyword());
            String compactKeyword = normKeyword.replaceAll("[^a-z0-9]", "");
            if (normKeyword.isEmpty()) {
                continue;
            }

            boolean matched = "EXACT".equalsIgnoreCase(rule.getMatchType())
                    ? normalizedText.matches(".*\\b" + Pattern.quote(normKeyword) + "\\b.*")
                    : normalizedText.contains(normKeyword)
                            || (!compactKeyword.isEmpty() && compactText.contains(compactKeyword));

            if (!matched) {
                continue;
            }

            if ("BLOCK".equalsIgnoreCase(rule.getAction())) {
                throw new BadRequestException("Bình luận chứa từ khóa không được phép");
            }
            if ("MASK".equalsIgnoreCase(rule.getAction())) {
                processedText = processedText.replaceAll("(?i)" + Pattern.quote(rule.getKeyword()), "***");
            } else if ("AUTO_SPAM".equalsIgnoreCase(rule.getAction())) {
                markAsSpam = true;
            }
        }

        return new SpamCheckResult(processedText, markAsSpam);
    }

    private int countUrls(String text) {
        Matcher matcher = URL_PATTERN.matcher(text);
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }

    private String normalize(String input) {
        if (input == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(input, Normalizer.Form.NFD);
        return decomposed
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase()
                .trim();
    }

    @Data
    @AllArgsConstructor
    public static class BannedKeywordRule {
        private Long id;
        private String keyword;
        private String matchType;
        private String action;
    }

    @Data
    @AllArgsConstructor
    public static class SpamCheckResult {
        private String processedText;
        private boolean spam;
    }
}
