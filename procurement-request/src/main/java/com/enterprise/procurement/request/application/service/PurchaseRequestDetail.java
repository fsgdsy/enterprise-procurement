package com.enterprise.procurement.request.application.service;

import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;
import com.enterprise.procurement.request.domain.model.ApprovalProcessInstance;
import com.enterprise.procurement.request.domain.model.PurchaseRequestItem;
import com.enterprise.procurement.request.domain.model.SupplementRequest;
import java.time.LocalDateTime;
import java.util.List;

public record PurchaseRequestDetail(
    Long id,
    String requestNo,
    Long applicantId,
    String applicantName,
    Long departmentId,
    String departmentName,
    String reason,
    PurchaseRequestStatus status,
    LocalDateTime submittedAt,
    List<PurchaseRequestItem> items,
    List<ApprovalRecordDetail> approvalRecords,
    List<SupplementRequest> supplementRequests,
    ApprovalProcessInstance latestApproval) {
}
