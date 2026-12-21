package IVS.CMS.controllers;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import IVS.CMS.services.Ga4AnalyticsService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/admin/analytics")
@RequiredArgsConstructor
public class Ga4AnalyticsController {

    private final Ga4AnalyticsService ga4AnalyticsService;

    @GetMapping("/overview")
    @PreAuthorize("@permissionService.hasPermission('analytics', 'VIEW')")
    public ResponseEntity<Map<String, Object>> getOverview(
            @RequestParam(value = "range", defaultValue = "7d") String range) {
        return ResponseEntity.ok(ga4AnalyticsService.getOverview(range));
    }

    @GetMapping("/top-posts")
    @PreAuthorize("@permissionService.hasPermission('analytics', 'VIEW')")
    public ResponseEntity<List<Map<String, Object>>> getTopPosts(
            @RequestParam(value = "range", defaultValue = "30d") String range,
            @RequestParam(value = "limit", defaultValue = "10") int limit) {
        return ResponseEntity.ok(ga4AnalyticsService.getTopPosts(range, limit));
    }

    @GetMapping("/posts/{postId}")
    @PreAuthorize("@permissionService.hasPermission('analytics', 'VIEW')")
    public ResponseEntity<Map<String, Object>> getPostAnalytics(
            @PathVariable("postId") long postId,
            @RequestParam(value = "range", defaultValue = "30d") String range) {
        return ResponseEntity.ok(ga4AnalyticsService.getPostAnalytics(postId, range));
    }

    @GetMapping("/breakdowns")
    @PreAuthorize("@permissionService.hasPermission('analytics', 'VIEW')")
    public ResponseEntity<Map<String, Object>> getBreakdowns(
            @RequestParam(value = "range", defaultValue = "30d") String range) {
        return ResponseEntity.ok(ga4AnalyticsService.getBreakdowns(range));
    }

    @PostMapping("/refresh")
    @PreAuthorize("@permissionService.hasPermission('analytics', 'VIEW')")
    public ResponseEntity<Map<String, Object>> refresh() {
        return ResponseEntity.ok(ga4AnalyticsService.refreshCache());
    }

    @GetMapping("/realtime")
    @PreAuthorize("@permissionService.hasPermission('analytics', 'VIEW')")
    public ResponseEntity<Map<String, Object>> getRealtime() {
        return ResponseEntity.ok(ga4AnalyticsService.getRealtime());
    }
}
