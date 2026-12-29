package com.enterprise.procurement.purchase.domain.model;

import com.enterprise.procurement.purchase.domain.enums.PurchaseTaskStatus;
import java.util.List;
import java.util.Objects;

/** 采购任务领域对象，包含来源申请、审批轮次、任务状态和任务项列表。 */
public record PurchaseTask(
    Long purchaseRequestId,
    int approvalRound,
    PurchaseTaskStatus status,
    List<PurchaseTaskItem> items) {

    /** 校验采购任务字段并复制任务项列表。 */
    public PurchaseTask {
        if (purchaseRequestId == null || purchaseRequestId <= 0) {
            throw new IllegalArgumentException("采购申请 ID 不合法");
        }
        if (approvalRound < 1) {
            throw new IllegalArgumentException("审批轮次必须从1开始");
        }
        if (status == null) {
            throw new IllegalArgumentException("采购任务状态不能为空");
        }
        if (items == null || items.isEmpty() || items.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("采购任务项不能为空");
        }
        items = List.copyOf(items);
    }

    /** 创建待处理的采购任务领域对象。 */
    public static PurchaseTask create(Long purchaseRequestId, int approvalRound, List<PurchaseTaskItem> items) {
        return new PurchaseTask(purchaseRequestId, approvalRound, PurchaseTaskStatus.PENDING_PROCESSING, items);
    }
}
