package com.enterprise.procurement.request.application.service;

/** 审批任务不存在。 */
public class ApprovalTaskNotFoundException extends RuntimeException {
    public ApprovalTaskNotFoundException() {
        super("审批任务不存在");
    }
}
