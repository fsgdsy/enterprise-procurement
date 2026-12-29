package com.enterprise.procurement.purchase.application.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** 报价录入用例返回结果，包含生成的报价单和报价明细标识。 */
public record QuotationCreationResult(
    Long quotationId,
    Long purchaseTaskId,
    Long supplierId,
    LocalDateTime quotedAt,
    LocalDateTime validUntil,
    List<ItemResult> items) {

    /** 报价录入返回的单条明细结果。 */
    public record ItemResult(
        Long quotationItemId,
        Long purchaseTaskItemId,
        BigDecimal quotedQuantity,
        BigDecimal unitPrice,
        String deliveryTerms) {
    }
}
