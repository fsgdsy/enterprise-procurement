package com.enterprise.procurement.request.application.service;

import java.util.List;

/** 分页查询结果。 */
public record PagedResult<T>(List<T> items, long total, int page, int size) {
}
