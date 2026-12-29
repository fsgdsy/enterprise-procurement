package com.enterprise.procurement.identity.application;

import com.enterprise.procurement.common.error.BusinessException;
import com.enterprise.procurement.common.error.ErrorCode;
import com.enterprise.procurement.identity.domain.model.UserAccount;
import com.enterprise.procurement.identity.infrastructure.persistence.IdentityUserRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** 登录用例，负责校验登录账号和密码。 */
@Service
@RequiredArgsConstructor
public class AuthService {
    private static final String INVALID_CREDENTIALS_MESSAGE = "用户名或密码错误";

    private final IdentityUserRepository identityUserRepository;
    private final PasswordVerifier passwordVerifier;

    /** 校验账号密码，成功返回用户信息，任何校验失败都按登录失败处理。 */
    public UserAccount login(String account, String password) {
        if (account == null || account.isBlank() || password == null || password.isBlank()) {
            throw new BusinessException(ErrorCode.UNAUTHENTICATED, INVALID_CREDENTIALS_MESSAGE);
        }
        Optional<UserAccount> found = identityUserRepository.findByAccount(account);
        if (found.isEmpty()) {
            throw new BusinessException(ErrorCode.UNAUTHENTICATED, INVALID_CREDENTIALS_MESSAGE);
        }
        UserAccount user = found.get();
        if (!passwordVerifier.matches(password, user.password())) {
            throw new BusinessException(ErrorCode.UNAUTHENTICATED, INVALID_CREDENTIALS_MESSAGE);
        }
        return user;
    }
}
