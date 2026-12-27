package com.enterprise.procurement.request.application.service;

import com.enterprise.procurement.request.domain.enums.ApprovalResult;
import java.time.LocalDateTime;

public record ApprovalRecordDetail(
    Long id,
    Long approvalTaskId,
    int nodeOrder,
    String nodeCode,
    String nodeName,
    Long approverId,
    String approverName,
    ApprovalResult result,
    String comment,
    LocalDateTime approvedAt) {
}
