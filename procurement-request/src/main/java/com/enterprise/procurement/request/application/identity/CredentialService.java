package com.enterprise.procurement.request.application.identity;

/** 登录凭证签发与校验端口，实现可替换为正式认证机制。 */
public interface CredentialService {
    String issue(Long userId);

    /**
     * 校验凭证并返回其中的用户 ID，无效或过期时抛出 {@link UnauthenticatedException}。
     */
    Long verify(String token);
}
