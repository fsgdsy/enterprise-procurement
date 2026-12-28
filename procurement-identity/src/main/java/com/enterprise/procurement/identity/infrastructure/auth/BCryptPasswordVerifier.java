package com.enterprise.procurement.identity.infrastructure.auth;

import com.enterprise.procurement.identity.application.PasswordVerifier;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/** BCrypt 密码比对实现。 */
@Component
public class BCryptPasswordVerifier implements PasswordVerifier {
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    /** 使用 BCrypt 校验明文密码是否匹配保存的哈希。 */
    @Override
    public boolean matches(String rawPassword, String encodedPassword) {
        return passwordEncoder.matches(rawPassword, encodedPassword);
    }
}
