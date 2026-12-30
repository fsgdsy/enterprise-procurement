package com.enterprise.procurement.purchase.interfaces.dto.response;

import com.enterprise.procurement.purchase.domain.enums.PurchaseOrderStatus;
import com.enterprise.procurement.purchase.domain.enums.PurchaseTaskStatus;
import java.math.BigDecimal;
import java.util.List;

/** 创建订单接口响应，返回任务状态和本次创建的订单列表。 */
public record CreateOrdersResult(
    Long taskId,
    PurchaseTaskStatus status,
    List<OrderResult> orders) {

    /** 创建订单响应中的单笔订单结构。 */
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
