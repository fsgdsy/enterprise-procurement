package com.enterprise.procurement.request.application.service;

import com.enterprise.procurement.request.domain.enums.ApprovalTaskStatus;
import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;

public record ApprovalDecision(
    Long taskId,
    Long purchaseRequestId,
    ApprovalTaskStatus taskStatus,
    PurchaseRequestStatus requestStatus) {
}
