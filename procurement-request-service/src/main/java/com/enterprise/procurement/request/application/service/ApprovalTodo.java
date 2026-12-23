package com.enterprise.procurement.request.application.service;

import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;
import java.time.LocalDateTime;

public record ApprovalTodo(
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
