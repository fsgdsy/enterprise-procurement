package com.enterprise.procurement.purchase.application.service;

/** 审批通过消息处理结果。 */
public enum PurchaseTaskReceiveOutcome {
    CREATED,
    REFRESHED,
    ALREADY_EXISTS,
    IGNORED
}
