package com.enterprise.procurement.request.interfaces.dto.response;

import com.enterprise.procurement.request.domain.enums.ApprovalProcessStatus;
import com.enterprise.procurement.request.domain.enums.ApprovalResult;
import com.enterprise.procurement.request.domain.enums.ApprovalTaskStatus;
import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;
import com.enterprise.procurement.request.domain.enums.SupplementRequestStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record PurchaseRequestDetailResult(
    Long id,
    String requestNo,
    Long applicantId,
    String applicantName,
    Long departmentId,
    String departmentName,
    String reason,
    PurchaseRequestStatus status,
    LocalDateTime submittedAt,
    List<ItemResult> items,
    List<ApprovalRecordResult> approvalRecords,
    List<SupplementRequestResult> supplementRequests,
    ApprovalProgressResult approvalProgress) {

    public record ItemResult(String itemName, String specification, BigDecimal quantity, String unit) {
    }

    public record ApprovalRecordResult(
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

    public record SupplementRequestResult(
        Long id,
        Long procurementTaskId,
        String reason,
        Object missingItems,
        SupplementRequestStatus status,
        LocalDateTime completedAt) {
    }

    public record ApprovalProgressResult(
        Long processInstanceId,
        int roundNo,
        ApprovalProcessStatus status,
        LocalDateTime startedAt,
        LocalDateTime endedAt,
        List<TaskResult> tasks) {
    }

    public record TaskResult(
        Long taskId,
        int nodeOrder,
        String nodeCode,
        String nodeName,
        Long approverId,
        String approverName,
        ApprovalTaskStatus status,
        LocalDateTime activatedAt,
        LocalDateTime completedAt) {
    }
}
