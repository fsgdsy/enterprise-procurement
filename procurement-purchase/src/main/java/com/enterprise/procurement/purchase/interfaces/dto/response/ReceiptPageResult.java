package com.enterprise.procurement.purchase.interfaces.dto.response;

import java.util.List;

/** 收货记录分页查询的响应数据。 */
public record ReceiptPageResult(List<ReceiptResult> items, long total, int page, int size) {
}
