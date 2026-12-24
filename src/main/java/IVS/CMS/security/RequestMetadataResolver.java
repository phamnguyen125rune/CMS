package IVS.CMS.security;

import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Extracts sanitized client metadata (device ID, IP, user agent, device label)
 * from the active HTTP request.
 */
public final class RequestMetadataResolver {

    public static final String DEVICE_ID_HEADER = "X-Device-Id";
    public static final String DEVICE_ID_COOKIE = "device_id";
    private static final int MAX_DEVICE_ID_LENGTH = 128;
    private static final int MAX_USER_AGENT_LENGTH = 512;

    private RequestMetadataResolver() {
    }

    public static HttpServletRequest currentRequest() {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes servletAttrs) {
            return servletAttrs.getRequest();
        }
        return null;
    }

    public static String currentDeviceId() {
        return resolveDeviceId(currentRequest());
    }

    public static String currentClientIp() {
        return resolveClientIp(currentRequest());
    }

    public static String currentUserAgent() {
        return resolveUserAgent(currentRequest());
    }

    public static String resolveDeviceId(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String headerVal = sanitizeDeviceId(request.getHeader(DEVICE_ID_HEADER));
        if (headerVal != null) {
            return headerVal;
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (DEVICE_ID_COOKIE.equals(cookie.getName())) {
                    String cookieVal = sanitizeDeviceId(cookie.getValue());
                    if (cookieVal != null) {
                        return cookieVal;
                    }
                }
            }
        }
        return null;
    }

    public static String resolveClientIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String first = forwarded.split(",")[0].trim();
            return first.length() > 64 ? first.substring(0, 64) : first;
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            String trimmed = realIp.trim();
            return trimmed.length() > 64 ? trimmed.substring(0, 64) : trimmed;
        }
        String remote = request.getRemoteAddr();
        if (remote == null || remote.isBlank()) {
            return null;
        }
        return remote.length() > 64 ? remote.substring(0, 64) : remote;
    }

    public static String resolveUserAgent(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String ua = request.getHeader("User-Agent");
        if (ua == null || ua.isBlank()) {
            return null;
        }
        String trimmed = ua.trim();
        return trimmed.length() > MAX_USER_AGENT_LENGTH ? trimmed.substring(0, MAX_USER_AGENT_LENGTH) : trimmed;
    }

    public static String resolveDeviceName(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return "Thiết bị không xác định";
        }
        String ua = userAgent.toLowerCase();

        String browser;
        if (ua.contains("edg/")) {
            browser = "Edge";
        } else if (ua.contains("opr/") || ua.contains("opera")) {
            browser = "Opera";
        } else if (ua.contains("chrome/") && !ua.contains("edg/")) {
            browser = "Chrome";
        } else if (ua.contains("firefox/")) {
            browser = "Firefox";
        } else if (ua.contains("safari/") && !ua.contains("chrome/")) {
            browser = "Safari";
        } else if (ua.contains("node") || ua.contains("undici")) {
            browser = "Trình duyệt web";
        } else {
            browser = "Trình duyệt";
        }

        String os;
        if (ua.contains("windows")) {
            os = "Windows";
        } else if (ua.contains("iphone") || ua.contains("ipad")) {
            os = "iOS";
        } else if (ua.contains("android")) {
            os = "Android";
        } else if (ua.contains("mac os x") || ua.contains("macintosh")) {
            os = "macOS";
        } else if (ua.contains("linux")) {
            os = "Linux";
        } else {
            os = "Không rõ hệ điều hành";
        }

        return browser + " · " + os;
    }

    public static String sanitizeDeviceId(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String cleaned = raw.trim().replaceAll("[^a-zA-Z0-9._:-]", "");
        if (cleaned.isEmpty()) {
            return null;
        }
        return cleaned.length() > MAX_DEVICE_ID_LENGTH ? cleaned.substring(0, MAX_DEVICE_ID_LENGTH) : cleaned;
    }
}
