package com.enterprise.procurement.purchase.interfaces.dto.request;

import com.enterprise.procurement.purchase.domain.model.AcceptanceRecord;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 提交验收记录接口的请求体。 */
public record AcceptanceRequestDto(
    BigDecimal inspectedQuantity,
    BigDecimal unqualifiedQuantity,
    LocalDateTime acceptedAt,
    String reason) {

    /** 把请求体转换成指定收货记录和验收人的验收记录领域对象。 */
    public AcceptanceRecord toDomain(Long receiptRecordId, Long acceptedBy) {
        return new AcceptanceRecord(receiptRecordId, inspectedQuantity, unqualifiedQuantity, reason,
            acceptedAt, acceptedBy);
    }
}
