package com.enterprise.procurement.identity.application;

/** 密码比对接口，用于校验输入的明文密码和保存的密码哈希是否一致。 */
public interface PasswordVerifier {

    /** 返回明文密码是否匹配保存的密码哈希。 */
    boolean matches(String rawPassword, String encodedPassword);
}
