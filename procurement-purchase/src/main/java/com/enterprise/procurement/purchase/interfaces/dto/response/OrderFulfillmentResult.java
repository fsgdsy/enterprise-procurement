package com.enterprise.procurement.purchase.interfaces.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 订单履约汇总查询接口的响应数据。 */
public record OrderFulfillmentResult(
    Long orderId,
    String orderNo,
    Long purchaseTaskItemId,
    Long supplierId,
    String supplierName,
    BigDecimal orderedQuantity,
    BigDecimal receivedQuantity,
    BigDecimal qualifiedQuantity,
    BigDecimal unqualifiedQuantity,
    BigDecimal undeliveredQuantity,
    LocalDateTime deliveryCompletedAt) {
}
