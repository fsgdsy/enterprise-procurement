package com.enterprise.procurement.request.interfaces.dto.response;

import com.enterprise.procurement.request.domain.enums.ApprovalTaskStatus;
import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;

public record ApprovalDecisionResult(
    Long taskId,
    Long purchaseRequestId,
    ApprovalTaskStatus taskStatus,
    PurchaseRequestStatus requestStatus) {
}
