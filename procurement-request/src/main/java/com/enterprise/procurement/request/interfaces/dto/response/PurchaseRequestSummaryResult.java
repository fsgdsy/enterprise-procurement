package com.enterprise.procurement.request.interfaces.dto.response;

import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;
import java.time.LocalDateTime;

public record PurchaseRequestSummaryResult(
    Long id,
    String requestNo,
    String reason,
    PurchaseRequestStatus status,
    LocalDateTime submittedAt,
    LocalDateTime createdAt) {
}
