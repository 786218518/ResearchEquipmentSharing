package edu.hebut.equipment.model;

import edu.hebut.equipment.config.ApiException;

public final class PageUtils {
    public static final int DEFAULT_PAGE = 1;
    public static final int DEFAULT_SIZE = 10;
    public static final int MAX_SIZE = 100;

    private PageUtils() {
    }

    public record PageQuery(int page, int size, long offset) {
    }

    public static PageQuery validate(Integer pageParam, Integer sizeParam) {
        int page = pageParam == null ? DEFAULT_PAGE : pageParam;
        int size = sizeParam == null ? DEFAULT_SIZE : sizeParam;
        if (page < 1) {
            throw ApiException.badRequest("页码 page 必须为大于等于 1 的整数");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw ApiException.badRequest("每页条数 size 必须为 1 至 100 之间的整数");
        }
        long offset;
        try {
            offset = Math.multiplyExact((long) (page - 1), (long) size);
        } catch (ArithmeticException ex) {
            throw ApiException.badRequest("分页偏移量超出允许范围");
        }
        return new PageQuery(page, size, offset);
    }

    public static int computeTotalPages(long total, int size) {
        if (total <= 0) {
            return 0;
        }
        long pages = (total - 1) / size + 1;
        return pages > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) pages;
    }
}
