package IVS.CMS.services;

import java.util.List;
import java.util.Map;

public interface Ga4AnalyticsService {
    Map<String, Object> getOverview(String range);

    List<Map<String, Object>> getTopPosts(String range, int limit);

    Map<String, Object> getPostAnalytics(long postId, String range);

    Map<String, Object> getBreakdowns(String range);

    Map<String, Object> refreshCache();

    Map<String, Object> getRealtime();
}
