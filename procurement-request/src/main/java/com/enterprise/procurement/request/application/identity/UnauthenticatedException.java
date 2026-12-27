package com.enterprise.procurement.request.application.identity;

/** 未登录、凭证无效或登录失败。 */
public class UnauthenticatedException extends RuntimeException {
    public UnauthenticatedException(String message) {
        super(message);
    }
}
