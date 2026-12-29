package com.enterprise.procurement.purchase.interfaces.mq;

/** PurchaseRequestApproved 消息报文。 */
public record PurchaseRequestApprovedMessage(
    String eventId,
    String eventType,
    String occurredAt,
    ApprovedData data) {

    /** 审批通过消息载荷，包含申请 ID 和审批轮次。 */
    public record ApprovedData(Long purchaseRequestId, Integer approvalRound) {
    }
}
