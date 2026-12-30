package com.enterprise.procurement.purchase.interfaces.dto.response;

import com.enterprise.procurement.purchase.domain.enums.PurchaseTaskStatus;
import java.math.BigDecimal;
import java.util.List;

/** 任务报价选项查询接口响应，包含任务状态和按任务项分组的报价候选。 */
public record QuotationOptionsResult(
    Long taskId,
    PurchaseTaskStatus status,
    List<ItemOptionsResult> items) {

    /** 任务项及其报价候选的响应结构。 */
    public record ItemOptionsResult(
        Long purchaseTaskItemId,
        String itemName,
        String specification,
        BigDecimal quantity,
        String unit,
        List<QuotationOptionResult> quotationOptions) {
    }

    /** 单条报价候选的响应结构。 */
    public record QuotationOptionResult(
        Long quotationId,
        Long quotationItemId,
        Long supplierId,
        BigDecimal quotedQuantity,
        BigDecimal unitPrice,
        String deliveryTerms) {
    }
}
