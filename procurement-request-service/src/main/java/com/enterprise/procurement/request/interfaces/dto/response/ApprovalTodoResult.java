package com.enterprise.procurement.request.interfaces.dto.response;

import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;
import java.time.LocalDateTime;

public record ApprovalTodoResult(
    Long taskId,
    Long processInstanceId,
    Long purchaseRequestId,
    int roundNo,
    int nodeOrder,
    String nodeCode,
    String nodeName,
    Long approverId,
    String approverName,
    LocalDateTime activatedAt,
    String requestNo,
    Long applicantId,
    String applicantName,
    Long departmentId,
    String departmentName,
    String reason,
    PurchaseRequestStatus requestStatus,
    LocalDateTime submittedAt) {
}
