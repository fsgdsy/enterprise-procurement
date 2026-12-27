package com.enterprise.procurement.request.infrastructure.persistence;

public class RequestNotFoundException extends RuntimeException {
    public RequestNotFoundException() {
        super("采购申请不存在");
    }
}