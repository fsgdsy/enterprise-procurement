package com.enterprise.procurement.identity.interfaces.dto.response;

/** 登录成功后返回的用户基本信息。 */
public record LoginResult(Long userId, String username, String roleCode) {
}
