package com.enterprise.procurement.request.interfaces.dto.response;

import java.util.List;

/** 列表分页响应。 */
public record PageResult<T>(List<T> items, long total, int page, int size) {
}
