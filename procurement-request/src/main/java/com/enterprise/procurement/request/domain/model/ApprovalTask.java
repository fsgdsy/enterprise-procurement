package com.enterprise.procurement.request.domain.model;

import com.enterprise.procurement.request.domain.enums.ApprovalTaskStatus;
import java.time.LocalDateTime;

/** 某一审批轮次中一个节点的审批任务。 */
public record ApprovalTask(
    Long id,
    int nodeOrder,
    String nodeCode,
    String nodeName,
    Long approverId,
    String approverName,
    ApprovalTaskStatus status,
    LocalDateTime activatedAt,
    LocalDateTime completedAt) {

    public ApprovalTask {
        if (nodeOrder < 1) {
            throw new IllegalArgumentException("节点顺序必须从1开始");
        }
        if (nodeCode == null || nodeCode.isBlank() || nodeCode.length() > 32) {
            throw new IllegalArgumentException("节点编码不能为空且不能超过32个字符");
        }
        if (nodeName == null || nodeName.isBlank() || nodeName.length() > 64) {
            throw new IllegalArgumentException("节点名称不能为空且不能超过64个字符");
        }
        if (approverId == null || approverId <= 0) {
            throw new IllegalArgumentException("审批人 ID 不合法");
        }
        if (approverName == null || approverName.isBlank() || approverName.length() > 64) {
            throw new IllegalArgumentException("审批人姓名不能为空且不能超过64个字符");
        }
        if (status == null) {
            throw new IllegalArgumentException("审批任务状态不能为空");
        }
        boolean timestampsValid = switch (status) {
            case WAITING -> activatedAt == null && completedAt == null;
            case ACTIVE -> activatedAt != null && completedAt == null;
            case APPROVED, REJECTED -> activatedAt != null && completedAt != null;
            case CANCELLED -> completedAt != null;
        };
        if (!timestampsValid) {
            throw new IllegalArgumentException("审批任务状态与时间不一致");
        }
    }

    public ApprovalTask activate(LocalDateTime now) {
        requireStatus(ApprovalTaskStatus.WAITING, "只有待激活任务可以被激活");
        if (now == null) {
            throw new IllegalArgumentException("激活时间不能为空");
        }
        return new ApprovalTask(id, nodeOrder, nodeCode, nodeName, approverId, approverName,
            ApprovalTaskStatus.ACTIVE, now, null);
    }

    public ApprovalTask approve(LocalDateTime now) {
        requireStatus(ApprovalTaskStatus.ACTIVE, "只有当前激活任务可以审批");
        if (now == null) {
            throw new IllegalArgumentException("审批时间不能为空");
        }
        return new ApprovalTask(id, nodeOrder, nodeCode, nodeName, approverId, approverName,
            ApprovalTaskStatus.APPROVED, activatedAt, now);
    }

    public ApprovalTask reject(LocalDateTime now) {
        requireStatus(ApprovalTaskStatus.ACTIVE, "只有当前激活任务可以驳回");
        if (now == null) {
            throw new IllegalArgumentException("审批时间不能为空");
        }
        return new ApprovalTask(id, nodeOrder, nodeCode, nodeName, approverId, approverName,
            ApprovalTaskStatus.REJECTED, activatedAt, now);
    }

    public ApprovalTask cancel(LocalDateTime now) {
        requireStatus(ApprovalTaskStatus.WAITING, "只有待激活任务可以被取消");
        if (now == null) {
            throw new IllegalArgumentException("取消时间不能为空");
        }
        return new ApprovalTask(id, nodeOrder, nodeCode, nodeName, approverId, approverName,
            ApprovalTaskStatus.CANCELLED, null, now);
    }

    private void requireStatus(ApprovalTaskStatus expected, String message) {
        if (status != expected) {
            throw new IllegalStateException(message);
        }
    }
}
