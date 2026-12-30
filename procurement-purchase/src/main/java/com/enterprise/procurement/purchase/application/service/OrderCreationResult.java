package com.enterprise.procurement.purchase.application.service;

import com.enterprise.procurement.purchase.domain.enums.PurchaseOrderStatus;
import com.enterprise.procurement.purchase.domain.enums.PurchaseTaskStatus;
import java.math.BigDecimal;
import java.util.List;

/** 创建订单用例返回结果，包含任务状态及本次创建的订单列表。 */
public record OrderCreationResult(
    Long taskId,
    PurchaseTaskStatus status,
    List<OrderResult> orders) {

    /** 创建订单返回的单笔订单结果。 */
    public record OrderResult(
        Long orderId,
        String orderNo,
        Long purchaseTaskItemId,
        Long quotationItemId,
        Long supplierId,
        String supplierName,
        BigDecimal orderedQuantity,
        BigDecimal unitPrice,
        PurchaseOrderStatus status) {
    }
}
