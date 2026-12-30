package com.enterprise.procurement.purchase.interfaces.dto.request;

import com.enterprise.procurement.purchase.domain.enums.ReceiptAcceptanceStatus;
import com.enterprise.procurement.purchase.domain.model.ReceiptRecord;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 登记收货记录接口的请求体。 */
public record ReceiptRequestDto(
    BigDecimal receivedQuantity,
    Boolean isLast,
    LocalDateTime receivedAt) {

    /** 把请求体转换成指定订单和登记人的收货记录领域对象。 */
    public ReceiptRecord toDomain(Long purchaseOrderId, Long receivedBy) {
        return new ReceiptRecord(purchaseOrderId, receivedQuantity, receivedAt, receivedBy,
            Boolean.TRUE.equals(isLast), ReceiptAcceptanceStatus.PENDING_ACCEPTANCE);
    }
}
