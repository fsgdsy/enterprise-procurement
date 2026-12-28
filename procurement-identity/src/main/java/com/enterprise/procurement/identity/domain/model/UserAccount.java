package com.enterprise.procurement.identity.domain.model;

import com.enterprise.procurement.identity.api.Role;

/** 用户账号信息，包含登录校验需要的密码哈希和角色。 */
public record UserAccount(
    Long userId,
    String account,
    String password,
    String username,
    Role role) {
}
