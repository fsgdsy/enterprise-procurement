package com.enterprise.procurement.request.application.service;

/** 列表分页参数，页码从 1 开始，每页数量限制上限。 */
public record PageQuery(int page, int size) {
    public static final int DEFAULT_PAGE = 1;
    public static final int DEFAULT_SIZE = 10;
    public static final int MAX_SIZE = 50;

    public PageQuery {
        if (page < 1) {
            throw new IllegalArgumentException("页码必须大于等于1");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new IllegalArgumentException("每页数量必须在1到" + MAX_SIZE + "之间");
        }
    }

    public int offset() {
        return (page - 1) * size;
    }
}
