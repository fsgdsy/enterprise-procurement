package com.enterprise.procurement.request.application.identity;

import org.springframework.stereotype.Service;

/** 登录用例：校验账号密码并签发凭证。 */
@Service
public class AuthService {
    private static final String INVALID_CREDENTIALS_MESSAGE = "用户名或密码错误";

    private final UserDirectory users;
    private final PasswordVerifier passwords;
    private final CredentialService credentials;

    public AuthService(UserDirectory users, PasswordVerifier passwords, CredentialService credentials) {
        this.users = users;
        this.passwords = passwords;
        this.credentials = credentials;
    }

    public String login(String account, String password) {
        if (account == null || account.isBlank() || password == null || password.isBlank()) {
            throw new UnauthenticatedException(INVALID_CREDENTIALS_MESSAGE);
        }
        UserAccount user = users.findByAccount(account)
            .orElseThrow(() -> new UnauthenticatedException(INVALID_CREDENTIALS_MESSAGE));
        if (!passwords.matches(password, user.passwordHash())) {
            throw new UnauthenticatedException(INVALID_CREDENTIALS_MESSAGE);
        }
        return credentials.issue(user.userId());
    }
}
