package IVS.CMS.domain;

import IVS.CMS.config.PaginationConfig;

/**
 * Tham số phân trang (1-based) dùng chung giữa Service và Repository.
 */
public record PageQuery(int page, int size) {

    public static PageQuery of(Integer page, Integer size, PaginationConfig config) {
        return of(page, size, config.getDefaultPage(), config.getDefaultSize(), config.getMaxSize());
    }

    public static PageQuery of(Integer page, Integer size, int defaultSize, PaginationConfig config) {
        return of(page, size, config.getDefaultPage(), defaultSize, config.getMaxSize());
    }

    public static PageQuery of(Integer page, Integer size, int defaultPage, int defaultSize, int maxSize) {
        int resolvedDefaultPage = Math.max(1, defaultPage);
        int resolvedMaxSize = Math.max(1, maxSize);
        int resolvedDefaultSize = Math.min(Math.max(1, defaultSize), resolvedMaxSize);

        int normalizedPage = (page != null && page >= resolvedDefaultPage) ? page : resolvedDefaultPage;
        int normalizedSize = (size != null && size >= 1) ? Math.min(size, resolvedMaxSize) : resolvedDefaultSize;
        int maxSafePage = (Integer.MAX_VALUE / normalizedSize) + 1;
        if (normalizedPage > maxSafePage) {
            normalizedPage = maxSafePage;
        }
        return new PageQuery(normalizedPage, normalizedSize);
    }

    public int offset() {
        long rawOffset = (long) (page - 1) * size;
        return (int) Math.min(rawOffset, Integer.MAX_VALUE);
    }

    public int totalPages(long totalElements) {
        return (int) Math.ceil((double) totalElements / size);
    }
}
