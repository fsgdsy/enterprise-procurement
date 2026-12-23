package com.enterprise.procurement.request.domain.model;

/** 一次审批通过或驳回后产生的新流程状态与对应的审批记录。 */
public record ApprovalTransition(ApprovalProcessInstance process, ApprovalRecord record) {

    public ApprovalTransition {
        if (process == null || record == null) {
            throw new IllegalArgumentException("审批流转结果不完整");
        }
    }
}
