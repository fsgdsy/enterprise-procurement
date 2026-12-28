package com.enterprise.procurement.identity.interfaces.dto.request;

/** 登录请求体，username 字段填写登录账号。 */
public record LoginRequest(String username, String password) {
}
