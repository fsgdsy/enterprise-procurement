package com.enterprise.procurement.request.infrastructure.persistence;

public class RequestWriteConflictException extends RuntimeException {
    public RequestWriteConflictException() {
        super("申请已被其他操作更新，请重新读取后重试");
    }
}