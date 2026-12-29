package com.enterprise.procurement.purchase.interfaces.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** 报价录入接口响应，返回完整报价单及全部明细标识。 */
public record QuotationResult(
    Long quotationId,
    Long supplierId,
    LocalDateTime quotedAt,
    LocalDateTime validUntil,
    List<ItemResult> items) {

    /** 报价单响应中的单条明细结果。 */
    public record ItemResult(
        Long quotationItemId,
        Long purchaseTaskItemId,
        BigDecimal quotedQuantity,
        BigDecimal unitPrice,
        String deliveryTerms) {
    }
}
