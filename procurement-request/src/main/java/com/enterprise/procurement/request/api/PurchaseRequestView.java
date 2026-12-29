package com.enterprise.procurement.request.api;

import java.util.List;

/** 采购申请内部查询视图，包含申请基本信息、当前状态、审批轮次和全部明细。 */
public record PurchaseRequestView(
    Long purchaseRequestId,
    String requestNo,
    String status,
    Integer approvalRound,
    Long applicantId,
    String applicantName,
    String reason,
    List<PurchaseRequestItemView> items) {
}
