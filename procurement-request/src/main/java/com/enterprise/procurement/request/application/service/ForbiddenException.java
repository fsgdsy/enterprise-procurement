package com.enterprise.procurement.request.application.service;

/** 当前用户无权执行该操作。 */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
