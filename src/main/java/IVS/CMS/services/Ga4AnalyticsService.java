package IVS.CMS.services;

import java.util.Map;

public interface Ga4AnalyticsService {
    Map<String, Object> getOverview(String range);

    Map<String, Object> getPostAnalytics(long postId, String range);

    Map<String, Object> refreshCache();

    Map<String, Object> getRealtime();

    Map<String, Object> getPostAnalyticsReport(
            int page,
            int size,
            String keyword,
            Long categoryId,
            Long authorId,
            String fromDate,
            String toDate,
            String sortBy,
            String sortDirection);
}
