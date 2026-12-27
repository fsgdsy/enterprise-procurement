package com.enterprise.procurement.request.application.service;

/** 同一事件 ID 对应了不同的补充要求内容。 */
public class SupplementEventConflictException extends RuntimeException {
    public SupplementEventConflictException(String message) {
        super(message);
    }
}
