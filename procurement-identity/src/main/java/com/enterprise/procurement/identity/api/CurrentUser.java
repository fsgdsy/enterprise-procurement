package com.enterprise.procurement.identity.api;

/** 当前请求的已认证用户身份，只说明用户是谁，不包含业务授权判断。 */
public record CurrentUser(Long userId, String username, Role role) {

    /** 判断当前用户是否拥有指定角色。 */
    public boolean hasRole(Role expectedRole) {
        return role == expectedRole;
    }
}
