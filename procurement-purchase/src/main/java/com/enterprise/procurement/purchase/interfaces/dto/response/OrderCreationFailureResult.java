package com.enterprise.procurement.purchase.interfaces.dto.response;

import java.util.List;

/** 创建订单因供应商资格不满足而失败时的响应 data 结构。 */
public record OrderCreationFailureResult(
    Long taskId,
    List<InvalidSelectionResult> invalidSelections) {

    /** 单条报价失效的任务项选择信息。 */
    public record InvalidSelectionResult(
        Long purchaseTaskItemId,
        String itemName,
        Long quotationItemId,
        Long supplierId,
        String supplierName,
        String qualificationStatus,
        String cooperationStatus,
        String reason) {
    }
}
