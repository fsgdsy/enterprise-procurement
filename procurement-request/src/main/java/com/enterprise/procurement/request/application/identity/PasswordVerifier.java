package com.enterprise.procurement.request.application.identity;

/** 密码哈希校验端口。 */
public interface PasswordVerifier {
    boolean matches(String rawPassword, String encodedPassword);
}
