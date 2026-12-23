package com.enterprise.procurement.request.domain.model;

import com.enterprise.procurement.request.domain.enums.ApprovalResult;
import java.time.LocalDateTime;

/** 追加写入的单次审批行为记录，只表达已发生的审批事实。 */
public record ApprovalRecord(
    Long id,
    Long purchaseRequestId,
    Long approvalTaskId,
    Long approverId,
    String approverName,
    ApprovalResult result,
    String comment,
    LocalDateTime approvedAt) {

    public ApprovalRecord {
        if (purchaseRequestId == null) {
            throw new IllegalArgumentException("申请 ID 不能为空");
        }
        if (approvalTaskId == null) {
            throw new IllegalArgumentException("审批任务 ID 不能为空");
        }
        if (approverId == null || approverId <= 0) {
            throw new IllegalArgumentException("审批人 ID 不合法");
        }
        if (approverName == null || approverName.isBlank() || approverName.length() > 64) {
            throw new IllegalArgumentException("审批人姓名不能为空且不能超过64个字符");
        }
        if (result == null) {
            throw new IllegalArgumentException("审批结果不能为空");
        }
        if (comment != null && comment.length() > 500) {
            throw new IllegalArgumentException("审批意见不能超过500个字符");
        }
        if (comment != null && comment.isBlank()) {
            comment = null;
        }
        if (result == ApprovalResult.REJECTED && comment == null) {
            throw new IllegalArgumentException("驳回意见不能为空");
        }
        if (approvedAt == null) {
            throw new IllegalArgumentException("审批时间不能为空");
        }
    }
}
