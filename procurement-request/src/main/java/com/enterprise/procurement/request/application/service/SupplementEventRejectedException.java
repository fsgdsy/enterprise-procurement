package com.enterprise.procurement.request.application.service;

/** 补充要求事件不可重试的业务拒绝，例如申请不存在或状态不允许。 */
public class SupplementEventRejectedException extends RuntimeException {
    public SupplementEventRejectedException(String message) {
        super(message);
    }

    public SupplementEventRejectedException(String message, Throwable cause) {
        super(message, cause);
    }
}
