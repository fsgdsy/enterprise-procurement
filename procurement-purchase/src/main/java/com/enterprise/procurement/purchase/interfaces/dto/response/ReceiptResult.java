package com.enterprise.procurement.purchase.interfaces.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 单条收货记录的响应数据，登记和查询共用。 */
public record ReceiptResult(
    Long receiptId,
    Long purchaseOrderId,
    BigDecimal receivedQuantity,
    boolean isLast,
    LocalDateTime receivedAt,
    Long receivedBy,
    String acceptanceStatus) {
}
