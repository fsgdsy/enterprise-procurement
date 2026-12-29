package com.enterprise.procurement.purchase.application.service;

/** 审批通过消息转换后的应用层入参。 */
public record PurchaseRequestApprovedCommand(
    String eventId,
    Long purchaseRequestId,
    int approvalRound) {
}
