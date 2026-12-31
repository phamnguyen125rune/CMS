package IVS.CMS.services.impl;

import java.io.InputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;

import com.google.analytics.data.v1beta.BatchRunReportsRequest;
import com.google.analytics.data.v1beta.BatchRunReportsResponse;
import com.google.analytics.data.v1beta.BetaAnalyticsDataClient;
import com.google.analytics.data.v1beta.BetaAnalyticsDataSettings;
import com.google.analytics.data.v1beta.DateRange;
import com.google.analytics.data.v1beta.Dimension;
import com.google.analytics.data.v1beta.Filter;
import com.google.analytics.data.v1beta.FilterExpression;
import com.google.analytics.data.v1beta.Metric;
import com.google.analytics.data.v1beta.OrderBy;
import com.google.analytics.data.v1beta.Row;
import com.google.analytics.data.v1beta.RunReportRequest;
import com.google.analytics.data.v1beta.RunReportResponse;
import com.google.analytics.data.v1beta.RunRealtimeReportRequest;
import com.google.analytics.data.v1beta.RunRealtimeReportResponse;
import com.google.api.gax.core.FixedCredentialsProvider;
import com.google.auth.oauth2.GoogleCredentials;

import IVS.CMS.config.PaginationConfig;
import IVS.CMS.domain.PageQuery;
import IVS.CMS.domain.Post;
import IVS.CMS.domain.constants.PostStatusEnum;
import IVS.CMS.repositories.PostRepository;
import IVS.CMS.services.Ga4AnalyticsService;
import IVS.CMS.services.dto.request.ReqPostFilterDTO;
import IVS.CMS.services.dto.response.ResPostListDTO;
import IVS.CMS.services.error.BadRequestException;
import IVS.CMS.services.error.ResourceNotFoundException;
import lombok.AllArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class Ga4AnalyticsServiceImpl implements Ga4AnalyticsService {

    private static final long CACHE_TTL_SECONDS = 600L;
    private static final long REFRESH_COOLDOWN_SECONDS = 30L;

    private final ResourceLoader resourceLoader;
    private final PostRepository postRepository;
    private final PaginationConfig paginationConfig;
    private final org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();
    private volatile Instant lastRefreshAt = Instant.EPOCH;

    @Value("${ga4.property-id:}")
    private String propertyId;

    @Value("${ga4.credentials-path:classpath:ga4-key.json}")
    private String credentialsPath;

    @Override
    public Map<String, Object> getOverview(String range) {
        int days = parseDays(range, 7);
        Map<String, Object> gaData = executeCached("overview:" + days, "overview",
                client -> fetchOverview(client, days));

        Long totalEmployees = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE deleted_at IS NULL", Long.class);
        Long totalPosts = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM posts WHERE status != 'deleted'", Long.class);
        Long pendingPosts = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM posts WHERE status = 'pending'", Long.class);
        Long pendingComments = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM comments WHERE status = 'pending'", Long.class);

        Map<String, Object> result = new LinkedHashMap<>(gaData);
        result.put("systemStats", Map.of(
                "totalEmployees", totalEmployees != null ? totalEmployees : 0L,
                "totalPosts", totalPosts != null ? totalPosts : 0L,
                "pendingPosts", pendingPosts != null ? pendingPosts : 0L,
                "pendingComments", pendingComments != null ? pendingComments : 0L));
        return result;
    }

    @Override
    public Map<String, Object> getPostAnalytics(long postId, String range) {
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Bài viết không tồn tại"));
        int days = parseDays(range, 30);
        return executeCached("post:" + postId + ":" + days, "post analytics",
                client -> fetchPostAnalytics(client, post, days));
    }

    @Override
    public Map<String, Object> refreshCache() {
        Instant now = Instant.now();
        if (now.isBefore(lastRefreshAt.plusSeconds(REFRESH_COOLDOWN_SECONDS))) {
            throw new BadRequestException("Vui lòng đợi vài giây trước khi làm mới lại thống kê");
        }
        cache.clear();
        lastRefreshAt = now;
        return Map.of("refreshed", true, "message", "Đã làm mới bộ nhớ đệm thống kê GA4");
    }

    @Override
    public Map<String, Object> getRealtime() {
        try (BetaAnalyticsDataClient client = createClient()) {
            RunRealtimeReportResponse summaryResp = client.runRealtimeReport(RunRealtimeReportRequest.newBuilder()
                    .setProperty(propertyName())
                    .addMetrics(Metric.newBuilder().setName("activeUsers"))
                    .addMetrics(Metric.newBuilder().setName("screenPageViews"))
                    .build());

            long activeUsers = 0;
            long pageViews = 0;
            if (!summaryResp.getRowsList().isEmpty()) {
                Row row = summaryResp.getRows(0);
                activeUsers = parseLong(row.getMetricValues(0).getValue());
                pageViews = parseLong(row.getMetricValues(1).getValue());
            }

            return Map.of(
                    "activeUsers", activeUsers,
                    "pageViews", pageViews);
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("GA4 realtime error: {}", e.getMessage(), e);
            throw new BadRequestException("Lỗi gọi GA4 realtime: " + e.getMessage());
        }
    }

    @Override
    public Map<String, Object> getPostAnalyticsReport(
            int page,
            int size,
            String keyword,
            Long categoryId,
            Long authorId,
            String fromDate,
            String toDate,
            String sortBy,
            String sortDirection) {
        String start = (fromDate != null && !fromDate.isBlank()) ? fromDate.trim() : "30daysAgo";
        String end = (toDate != null && !toDate.isBlank()) ? toDate.trim() : "today";
        String cacheKey = "post-report:" + start + ":" + end;

        Map<String, Map<String, Object>> gaBySlug = executeCached(cacheKey, "post-report", client -> {
            RunReportResponse response = client.runReport(RunReportRequest.newBuilder()
                    .setProperty(propertyName())
                    .addDateRanges(DateRange.newBuilder().setStartDate(start).setEndDate(end))
                    .addDimensions(Dimension.newBuilder().setName("pagePath"))
                    .addMetrics(Metric.newBuilder().setName("screenPageViews"))
                    .addMetrics(Metric.newBuilder().setName("totalUsers"))
                    .addMetrics(Metric.newBuilder().setName("sessions"))
                    .addMetrics(Metric.newBuilder().setName("userEngagementDuration"))
                    .addMetrics(Metric.newBuilder().setName("engagementRate"))
                    .setDimensionFilter(pathFilter(Filter.StringFilter.MatchType.CONTAINS, "/bai-viet/"))
                    .setLimit(1000)
                    .build());

            Map<String, Map<String, Object>> map = new LinkedHashMap<>();
            for (Row row : response.getRowsList()) {
                String slug = extractSlugFromPath(row.getDimensionValues(0).getValue());
                if (slug == null || slug.isBlank()) continue;
                long views = parseLong(row.getMetricValues(0).getValue());
                long users = parseLong(row.getMetricValues(1).getValue());
                long sessions = parseLong(row.getMetricValues(2).getValue());
                double engDuration = parseDouble(row.getMetricValues(3).getValue());
                double engRate = parseDouble(row.getMetricValues(4).getValue());
                long avgEngTime = users > 0 ? Math.round(engDuration / users) : 0L;

                map.put(slug, Map.of(
                        "pageViews", views,
                        "totalUsers", users,
                        "sessions", sessions,
                        "averageEngagementTime", avgEngTime,
                        "engagementRate", Math.round(engRate * 1000.0) / 10.0));
            }
            return map;
        });

        ReqPostFilterDTO filter = new ReqPostFilterDTO();
        filter.setStatus(PostStatusEnum.PUBLISHED.name());
        filter.setKeyword(keyword);
        filter.setCategoryId(categoryId);
        filter.setAuthorId(authorId);
        List<ResPostListDTO> posts = postRepository.findAll(filter, 500, 0);

        Map<Long, Long> commentCounts = new LinkedHashMap<>();
        jdbcTemplate.query(
                "SELECT post_id, COUNT(*) AS cnt FROM comments WHERE status = 'approved' GROUP BY post_id",
                rs -> {
                    commentCounts.put(rs.getLong("post_id"), rs.getLong("cnt"));
                });

        List<Map<String, Object>> rows = new ArrayList<>();
        for (ResPostListDTO p : posts) {
            Map<String, Object> ga = gaBySlug.getOrDefault(p.getSlug(), Map.of());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("postId", p.getId());
            row.put("title", p.getTitle());
            row.put("slug", p.getSlug());
            row.put("publishedAt", p.getPublishedAt() != null ? p.getPublishedAt().toString() : null);
            row.put("commentCount", commentCounts.getOrDefault(p.getId(), 0L));
            row.put("pageViews", ((Number) ga.getOrDefault("pageViews", 0L)).longValue());
            row.put("totalUsers", ((Number) ga.getOrDefault("totalUsers", 0L)).longValue());
            row.put("sessions", ((Number) ga.getOrDefault("sessions", 0L)).longValue());
            row.put("averageEngagementTime", ((Number) ga.getOrDefault("averageEngagementTime", 0L)).longValue());
            row.put("engagementRate", ((Number) ga.getOrDefault("engagementRate", 0.0)).doubleValue());
            rows.add(row);
        }

        String sortField = (sortBy != null && !sortBy.isBlank()) ? sortBy : "pageViews";
        boolean asc = "ASC".equalsIgnoreCase(sortDirection);
        rows.sort((a, b) -> {
            Object va = a.get(sortField);
            Object vb = b.get(sortField);
            int cmp = 0;
            if (va instanceof Number na && vb instanceof Number nb) {
                cmp = Double.compare(na.doubleValue(), nb.doubleValue());
            } else {
                cmp = String.valueOf(va).compareTo(String.valueOf(vb));
            }
            return asc ? cmp : -cmp;
        });

        PageQuery pagination = PageQuery.of(page, size, this.paginationConfig);
        int totalElements = rows.size();
        int totalPages = pagination.totalPages(totalElements);
        int fromIdx = pagination.offset();
        List<Map<String, Object>> pageItems = fromIdx >= totalElements
                ? List.of()
                : rows.subList(fromIdx, Math.min(fromIdx + pagination.size(), totalElements));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("items", pageItems);
        result.put("totalElements", totalElements);
        result.put("totalPages", totalPages);
        result.put("page", pagination.page());
        result.put("size", pagination.size());
        return result;
    }

    private Map<String, Object> fetchOverview(BetaAnalyticsDataClient client, int days) {
        RunReportResponse currentDaily = client.runReport(RunReportRequest.newBuilder()
                .setProperty(propertyName())
                .addDateRanges(DateRange.newBuilder().setStartDate(days + "daysAgo").setEndDate("today"))
                .addDimensions(Dimension.newBuilder().setName("date"))
                .addMetrics(Metric.newBuilder().setName("activeUsers"))
                .addMetrics(Metric.newBuilder().setName("sessions"))
                .addMetrics(Metric.newBuilder().setName("screenPageViews"))
                .addMetrics(Metric.newBuilder().setName("averageSessionDuration"))
                .addOrderBys(OrderBy.newBuilder()
                        .setDimension(OrderBy.DimensionOrderBy.newBuilder().setDimensionName("date")))
                .build());

        RunReportResponse prevSummary = client.runReport(RunReportRequest.newBuilder()
                .setProperty(propertyName())
                .addDateRanges(DateRange.newBuilder()
                        .setStartDate((days * 2) + "daysAgo")
                        .setEndDate((days + 1) + "daysAgo"))
                .addMetrics(Metric.newBuilder().setName("activeUsers"))
                .addMetrics(Metric.newBuilder().setName("sessions"))
                .addMetrics(Metric.newBuilder().setName("screenPageViews"))
                .addMetrics(Metric.newBuilder().setName("averageSessionDuration"))
                .build());

        long curUsers = 0, curSessions = 0, curViews = 0;
        double curDurationSum = 0;
        List<Map<String, Object>> series = new ArrayList<>();

        for (Row row : currentDaily.getRowsList()) {
            long u = parseLong(row.getMetricValues(0).getValue());
            long s = parseLong(row.getMetricValues(1).getValue());
            long v = parseLong(row.getMetricValues(2).getValue());
            curUsers += u;
            curSessions += s;
            curViews += v;
            curDurationSum += parseDouble(row.getMetricValues(3).getValue()) * s;
            series.add(Map.of(
                    "date", formatGaDate(row.getDimensionValues(0).getValue()),
                    "activeUsers", u,
                    "sessions", s,
                    "pageViews", v));
        }

        long avgDuration = curSessions > 0 ? Math.round(curDurationSum / curSessions) : 0;
        long prevUsers = 0, prevSessions = 0, prevViews = 0, prevAvgDur = 0;
        if (!prevSummary.getRowsList().isEmpty()) {
            Row p = prevSummary.getRows(0);
            prevUsers = parseLong(p.getMetricValues(0).getValue());
            prevSessions = parseLong(p.getMetricValues(1).getValue());
            prevViews = parseLong(p.getMetricValues(2).getValue());
            prevAvgDur = Math.round(parseDouble(p.getMetricValues(3).getValue()));
        }

        Map<String, Object> kpis = new LinkedHashMap<>();
        kpis.put("activeUsers", kpiItem(curUsers, prevUsers));
        kpis.put("sessions", kpiItem(curSessions, prevSessions));
        kpis.put("pageViews", kpiItem(curViews, prevViews));
        kpis.put("avgSessionDurationSec", kpiItem(avgDuration, prevAvgDur));

        Map<String, Object> breakdowns = fetchBreakdowns(client, days);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("range", days + "d");
        result.put("kpis", kpis);
        result.put("series", series);
        result.put("channels", breakdowns.get("channels"));
        result.put("devices", breakdowns.get("devices"));
        return result;
    }

    private Map<String, Object> fetchPostAnalytics(BetaAnalyticsDataClient client, Post post, int days) {
        FilterExpression slugFilter = pathFilter(Filter.StringFilter.MatchType.ENDS_WITH,
                "/bai-viet/" + post.getSlug());
        BatchRunReportsResponse batch = client.batchRunReports(BatchRunReportsRequest.newBuilder()
                .setProperty(propertyName())
                .addRequests(RunReportRequest.newBuilder()
                        .addDateRanges(DateRange.newBuilder().setStartDate(days + "daysAgo").setEndDate("today"))
                        .addDimensions(Dimension.newBuilder().setName("date"))
                        .addMetrics(Metric.newBuilder().setName("screenPageViews"))
                        .addMetrics(Metric.newBuilder().setName("activeUsers"))
                        .addMetrics(Metric.newBuilder().setName("sessions"))
                        .addMetrics(Metric.newBuilder().setName("userEngagementDuration"))
                        .setDimensionFilter(slugFilter)
                        .addOrderBys(OrderBy.newBuilder()
                                .setDimension(OrderBy.DimensionOrderBy.newBuilder().setDimensionName("date"))))
                .addRequests(RunReportRequest.newBuilder()
                        .addDateRanges(DateRange.newBuilder().setStartDate(days + "daysAgo").setEndDate("today"))
                        .addDimensions(Dimension.newBuilder().setName("sessionDefaultChannelGroup"))
                        .addMetrics(Metric.newBuilder().setName("sessions"))
                        .setDimensionFilter(slugFilter))
                .build());

        long totalViews = 0, totalUsers = 0, totalSessions = 0;
        double totalEngagementDuration = 0;
        List<Map<String, Object>> series = new ArrayList<>();
        for (Row row : batch.getReports(0).getRowsList()) {
            long views = parseLong(row.getMetricValues(0).getValue());
            long users = parseLong(row.getMetricValues(1).getValue());
            long sessions = parseLong(row.getMetricValues(2).getValue());
            double engDur = parseDouble(row.getMetricValues(3).getValue());
            totalViews += views;
            totalUsers += users;
            totalSessions += sessions;
            totalEngagementDuration += engDur;
            series.add(Map.of(
                    "date", formatGaDate(row.getDimensionValues(0).getValue()),
                    "pageViews", views,
                    "activeUsers", users));
        }

        long avgEngagementTime = totalUsers > 0 ? Math.round(totalEngagementDuration / totalUsers) : 0L;

        List<Map<String, Object>> channels = new ArrayList<>();
        for (Row row : batch.getReports(1).getRowsList()) {
            channels.add(Map.of(
                    "channel", row.getDimensionValues(0).getValue(),
                    "sessions", parseLong(row.getMetricValues(0).getValue())));
        }

        return Map.of(
                "postId", post.getPostId(),
                "slug", post.getSlug(),
                "gaTotals", Map.of(
                        "pageViews", totalViews,
                        "activeUsers", totalUsers,
                        "sessions", totalSessions,
                        "averageEngagementTime", avgEngagementTime),
                "series", series,
                "channels", channels);
    }

    private Map<String, Object> fetchBreakdowns(BetaAnalyticsDataClient client, int days) {
        BatchRunReportsResponse batch = client.batchRunReports(BatchRunReportsRequest.newBuilder()
                .setProperty(propertyName())
                .addRequests(breakdownRequest(days, "sessionDefaultChannelGroup"))
                .addRequests(breakdownRequest(days, "deviceCategory"))
                .build());

        return Map.of(
                "channels", mapBreakdownRows(batch.getReports(0), "channel"),
                "devices", mapBreakdownRows(batch.getReports(1), "device"));
    }

    private RunReportRequest.Builder breakdownRequest(int days, String dimension) {
        return RunReportRequest.newBuilder()
                .addDateRanges(DateRange.newBuilder().setStartDate(days + "daysAgo").setEndDate("today"))
                .addDimensions(Dimension.newBuilder().setName(dimension))
                .addMetrics(Metric.newBuilder().setName("sessions"))
                .addMetrics(Metric.newBuilder().setName("activeUsers"));
    }

    private List<Map<String, Object>> mapBreakdownRows(RunReportResponse report, String keyName) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Row row : report.getRowsList()) {
            list.add(Map.of(
                    keyName, row.getDimensionValues(0).getValue(),
                    "sessions", parseLong(row.getMetricValues(0).getValue()),
                    "activeUsers", parseLong(row.getMetricValues(1).getValue())));
        }
        return list;
    }

    private FilterExpression pathFilter(Filter.StringFilter.MatchType matchType, String value) {
        return FilterExpression.newBuilder()
                .setFilter(Filter.newBuilder()
                        .setFieldName("pagePath")
                        .setStringFilter(Filter.StringFilter.newBuilder().setMatchType(matchType).setValue(value)))
                .build();
    }

    @SuppressWarnings("unchecked")
    private <T> T executeCached(String cacheKey, String label, Ga4Callback<T> callback) {
        CacheEntry hit = cache.get(cacheKey);
        if (hit != null && !Instant.now().isAfter(hit.createdAt.plusSeconds(CACHE_TTL_SECONDS))) {
            return (T) hit.data;
        }
        try (BetaAnalyticsDataClient client = createClient()) {
            T data = callback.run(client);
            cache.put(cacheKey, new CacheEntry(data, Instant.now()));
            return data;
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("GA4 {} error: {}", label, e.getMessage(), e);
            throw new BadRequestException("Lỗi gọi GA4 " + label + ": " + e.getMessage());
        }
    }

    private BetaAnalyticsDataClient createClient() throws Exception {
        if (propertyId == null || propertyId.isBlank()) {
            throw new BadRequestException("Chưa cấu hình ga4.property-id");
        }
        Resource resource = resourceLoader.getResource(credentialsPath);
        if (!resource.exists()) {
            throw new BadRequestException("Không tìm thấy file credentials GA4: " + credentialsPath);
        }
        try (InputStream is = resource.getInputStream()) {
            GoogleCredentials credentials = GoogleCredentials.fromStream(is)
                    .createScoped(List.of("https://www.googleapis.com/auth/analytics.readonly"));
            return BetaAnalyticsDataClient.create(BetaAnalyticsDataSettings.newBuilder()
                    .setCredentialsProvider(FixedCredentialsProvider.create(credentials))
                    .build());
        }
    }

    private String propertyName() {
        return "properties/" + propertyId.trim();
    }

    private int parseDays(String range, int defaultDays) {
        if ("7d".equalsIgnoreCase(range))
            return 7;
        if ("30d".equalsIgnoreCase(range))
            return 30;
        if ("90d".equalsIgnoreCase(range))
            return 90;
        return defaultDays;
    }

    private String extractSlugFromPath(String pagePath) {
        int idx = pagePath.indexOf("/bai-viet/");
        if (idx < 0)
            return null;
        String tail = pagePath.substring(idx + "/bai-viet/".length());
        int qIdx = tail.indexOf('?');
        if (qIdx >= 0)
            tail = tail.substring(0, qIdx);
        return tail.replaceAll("/+$", "");
    }

    private String formatGaDate(String raw) {
        if (raw != null && raw.length() == 8) {
            return raw.substring(0, 4) + "-" + raw.substring(4, 6) + "-" + raw.substring(6, 8);
        }
        return raw;
    }

    private Map<String, Object> kpiItem(long current, long previous) {
        double delta = previous > 0 ? Math.round(((current - previous) * 1000.0) / previous) / 10.0 : 0.0;
        return Map.of("value", current, "deltaPct", delta);
    }

    private long parseLong(String value) {
        try {
            return Long.parseLong(value);
        } catch (Exception e) {
            return 0L;
        }
    }

    private double parseDouble(String value) {
        try {
            return Double.parseDouble(value);
        } catch (Exception e) {
            return 0.0;
        }
    }

    @FunctionalInterface
    private interface Ga4Callback<T> {
        T run(BetaAnalyticsDataClient client) throws Exception;
    }

    @AllArgsConstructor
    private static class CacheEntry {
        private final Object data;
        private final Instant createdAt;
    }
}
