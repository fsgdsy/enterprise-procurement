package com.enterprise.procurement.request.application.service;

import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;
import java.time.LocalDateTime;

/** 我的申请列表摘要。 */
public record PurchaseRequestSummary(
    Long id,
    String requestNo,
    String reason,
    PurchaseRequestStatus status,
    LocalDateTime submittedAt,
    LocalDateTime createdAt) {
}
