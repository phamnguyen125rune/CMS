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

import IVS.CMS.domain.Post;
import IVS.CMS.repositories.PostRepository;
import IVS.CMS.services.Ga4AnalyticsService;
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

    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();
    private volatile Instant lastRefreshAt = Instant.EPOCH;

    @Value("${ga4.property-id:}")
    private String propertyId;

    @Value("${ga4.credentials-path:classpath:ga4-key.json}")
    private String credentialsPath;

    @Override
    public Map<String, Object> getOverview(String range) {
        int days = parseDays(range, 7);
        return executeCached("overview:" + days, "overview", client -> fetchOverview(client, days));
    }

    @Override
    public List<Map<String, Object>> getTopPosts(String range, int limit) {
        int days = parseDays(range, 30);
        int safeLimit = Math.max(1, Math.min(limit, 50));
        return executeCached("top-posts:" + days + ":" + safeLimit, "top-posts",
                client -> fetchTopPosts(client, days, safeLimit));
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
    public Map<String, Object> getBreakdowns(String range) {
        int days = parseDays(range, 30);
        return executeCached("breakdowns:" + days, "breakdowns", client -> fetchBreakdowns(client, days));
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

            RunRealtimeReportResponse perMinResp = client.runRealtimeReport(RunRealtimeReportRequest.newBuilder()
                    .setProperty(propertyName())
                    .addDimensions(Dimension.newBuilder().setName("minutesAgo"))
                    .addMetrics(Metric.newBuilder().setName("activeUsers"))
                    .build());

            Map<Integer, Long> minMap = new LinkedHashMap<>();
            for (int m = 29; m >= 0; m--) {
                minMap.put(m, 0L);
            }
            for (Row row : perMinResp.getRowsList()) {
                int m = (int) parseLong(row.getDimensionValues(0).getValue());
                if (minMap.containsKey(m)) {
                    minMap.put(m, parseLong(row.getMetricValues(0).getValue()));
                }
            }
            List<Map<String, Object>> perMinute = new ArrayList<>();
            for (Map.Entry<Integer, Long> entry : minMap.entrySet()) {
                perMinute.add(Map.of("minutesAgo", entry.getKey(), "activeUsers", entry.getValue()));
            }

            RunRealtimeReportResponse pagesResp = client.runRealtimeReport(RunRealtimeReportRequest.newBuilder()
                    .setProperty(propertyName())
                    .addDimensions(Dimension.newBuilder().setName("unifiedScreenName"))
                    .addMetrics(Metric.newBuilder().setName("activeUsers"))
                    .addMetrics(Metric.newBuilder().setName("screenPageViews"))
                    .setLimit(20)
                    .build());

            List<Map<String, Object>> pages = new ArrayList<>();
            for (Row row : pagesResp.getRowsList()) {
                pages.add(Map.of(
                        "pagePath", row.getDimensionValues(0).getValue(),
                        "activeUsers", parseLong(row.getMetricValues(0).getValue()),
                        "pageViews", parseLong(row.getMetricValues(1).getValue())));
            }

            return Map.of(
                    "activeUsers", activeUsers,
                    "pageViews", pageViews,
                    "perMinute", perMinute,
                    "pages", pages);
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("GA4 realtime error: {}", e.getMessage(), e);
            throw new BadRequestException("Lỗi gọi GA4 realtime: " + e.getMessage());
        }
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

        return Map.of("range", days + "d", "kpis", kpis, "series", series);
    }

    private List<Map<String, Object>> fetchTopPosts(BetaAnalyticsDataClient client, int days, int limit) {
        RunReportResponse response = client.runReport(RunReportRequest.newBuilder()
                .setProperty(propertyName())
                .addDateRanges(DateRange.newBuilder().setStartDate(days + "daysAgo").setEndDate("today"))
                .addDimensions(Dimension.newBuilder().setName("pagePath"))
                .addMetrics(Metric.newBuilder().setName("screenPageViews"))
                .addMetrics(Metric.newBuilder().setName("activeUsers"))
                .setDimensionFilter(pathFilter(Filter.StringFilter.MatchType.CONTAINS, "/bai-viet/"))
                .setLimit(limit * 2L)
                .build());

        List<Map<String, Object>> items = new ArrayList<>();
        for (Row row : response.getRowsList()) {
            String pagePath = row.getDimensionValues(0).getValue();
            String slug = extractSlugFromPath(pagePath);
            Optional<Post> postOpt = slug != null && !slug.isBlank() ? postRepository.findBySlug(slug)
                    : Optional.empty();
            if (postOpt.isEmpty())
                continue;

            Post post = postOpt.get();
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("postId", post.getPostId());
            item.put("title", post.getTitle());
            item.put("slug", post.getSlug());
            item.put("pagePath", pagePath);
            item.put("gaPageViews", parseLong(row.getMetricValues(0).getValue()));
            item.put("gaActiveUsers", parseLong(row.getMetricValues(1).getValue()));
            items.add(item);
            if (items.size() >= limit)
                break;
        }
        return items;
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
                        .setDimensionFilter(slugFilter)
                        .addOrderBys(OrderBy.newBuilder()
                                .setDimension(OrderBy.DimensionOrderBy.newBuilder().setDimensionName("date"))))
                .addRequests(RunReportRequest.newBuilder()
                        .addDateRanges(DateRange.newBuilder().setStartDate(days + "daysAgo").setEndDate("today"))
                        .addDimensions(Dimension.newBuilder().setName("sessionDefaultChannelGroup"))
                        .addMetrics(Metric.newBuilder().setName("sessions"))
                        .setDimensionFilter(slugFilter))
                .build());

        long totalViews = 0, totalUsers = 0;
        List<Map<String, Object>> series = new ArrayList<>();
        for (Row row : batch.getReports(0).getRowsList()) {
            long views = parseLong(row.getMetricValues(0).getValue());
            long users = parseLong(row.getMetricValues(1).getValue());
            totalViews += views;
            totalUsers += users;
            series.add(Map.of(
                    "date", formatGaDate(row.getDimensionValues(0).getValue()),
                    "pageViews", views,
                    "activeUsers", users));
        }

        List<Map<String, Object>> channels = new ArrayList<>();
        for (Row row : batch.getReports(1).getRowsList()) {
            channels.add(Map.of(
                    "channel", row.getDimensionValues(0).getValue(),
                    "sessions", parseLong(row.getMetricValues(0).getValue())));
        }

        return Map.of(
                "postId", post.getPostId(),
                "slug", post.getSlug(),
                "gaTotals", Map.of("pageViews", totalViews, "activeUsers", totalUsers),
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
