package IVS.CMS.domain;

/**
 * Tham số phân trang đã chuẩn hóa (1-based) dùng chung giữa Service và Repository.
 */
public record PageQuery(int page, int size) {

    public static final int DEFAULT_PAGE = 1;
    public static final int DEFAULT_SIZE = 10;
    public static final int MAX_SIZE = 100;

    public static PageQuery of(int page, int size) {
        return of(page, size, DEFAULT_SIZE);
    }

    public static PageQuery of(Integer page, Integer size, int defaultSize) {
        int resolvedDefault = defaultSize > 0 ? Math.min(defaultSize, MAX_SIZE) : DEFAULT_SIZE;
        int normalizedPage = (page != null && page >= DEFAULT_PAGE) ? page : DEFAULT_PAGE;
        int normalizedSize = (size != null && size >= 1) ? Math.min(size, MAX_SIZE) : resolvedDefault;
        return new PageQuery(normalizedPage, normalizedSize);
    }

    public int offset() {
        return (page - 1) * size;
    }

    public int totalPages(long totalElements) {
        return (int) Math.ceil((double) totalElements / size);
    }
}
