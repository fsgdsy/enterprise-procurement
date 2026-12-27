package com.enterprise.procurement.request.application.identity;

import java.util.Objects;
import java.util.Set;

/**
 * 当前请求的操作者身份，不可变。由接口层构造后显式传给应用服务，
 * 领域层与持久化层不依赖本类型。
 */
public record CurrentUser(
    Long userId,
    String username,
    Long departmentId,
    String departmentName,
    Set<Role> roles) {

    public CurrentUser {
        if (userId == null) {
            throw new IllegalArgumentException("用户 ID 不能为空");
        }
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("用户姓名不能为空");
        }
        if (departmentId == null) {
            throw new IllegalArgumentException("部门 ID 不能为空");
        }
        if (departmentName == null || departmentName.isBlank()) {
            throw new IllegalArgumentException("部门名称不能为空");
        }
        if (roles == null || roles.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("角色集合不合法");
        }
        roles = Set.copyOf(roles);
    }

    public boolean hasRole(Role role) {
        return roles.contains(role);
    }
}
