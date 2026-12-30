package com.enterprise.procurement.purchase.interfaces.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 提交验收记录接口的响应数据。 */
public record AcceptanceResult(
    Long acceptanceRecordId,
    Long receiptId,
    String acceptanceStatus,
    BigDecimal inspectedQuantity,
    BigDecimal unqualifiedQuantity,
    String reason,
    LocalDateTime acceptedAt,
    Long acceptedBy) {
}
