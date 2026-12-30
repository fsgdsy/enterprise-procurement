package com.enterprise.procurement.purchase.application.service;

import com.enterprise.procurement.purchase.domain.enums.PurchaseTaskStatus;
import java.math.BigDecimal;
import java.util.List;

/** 任务报价选项查询结果，按任务项组织可选的报价明细。 */
public record QuotationOptionsQueryResult(
    Long taskId,
    PurchaseTaskStatus status,
    List<ItemOptionsResult> items) {

    /** 任务项及其对应的报价候选列表。 */
    public record ItemOptionsResult(
        Long purchaseTaskItemId,
        String itemName,
        String specification,
        BigDecimal quantity,
        String unit,
        List<QuotationOptionResult> quotationOptions) {
    }

    /** 单个报价明细候选的只读信息。 */
    public record QuotationOptionResult(
        Long quotationId,
        Long quotationItemId,
        Long supplierId,
        BigDecimal quotedQuantity,
        BigDecimal unitPrice,
        String deliveryTerms) {
    }
}
