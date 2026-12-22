package com.enterprise.procurement.request.application.identity;

import java.util.Set;

/**
 * 用户资料与登录凭证。密码哈希只用于登录校验，不进入 CurrentUser。
 */
public record UserAccount(
    Long userId,
    String account,
    String passwordHash,
    String username,
    Long departmentId,
    String departmentName,
    Set<Role> roles) {

    public CurrentUser toCurrentUser() {
        return new CurrentUser(userId, username, departmentId, departmentName, roles);
    }
}
