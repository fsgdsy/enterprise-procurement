package com.enterprise.procurement.purchase.domain.model;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/** 报价单领域对象，属于一个采购任务和一家供应商，包含多个报价明细。 */
public record Quotation(
    Long purchaseTaskId,
    Long supplierId,
    LocalDateTime quotedAt,
    LocalDateTime validUntil,
    List<QuotationItem> items) {

    /** 校验报价单字段并复制报价明细列表。 */
    public Quotation {
        if (purchaseTaskId == null || purchaseTaskId <= 0) {
            throw new IllegalArgumentException("采购任务 ID 不合法");
        }
        if (supplierId == null || supplierId <= 0) {
            throw new IllegalArgumentException("供应商 ID 不合法");
        }
        if (quotedAt == null) {
            throw new IllegalArgumentException("报价时间不能为空");
        }
        if (items == null || items.isEmpty() || items.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("报价明细不能为空");
        }
        items = List.copyOf(items);
    }
}
