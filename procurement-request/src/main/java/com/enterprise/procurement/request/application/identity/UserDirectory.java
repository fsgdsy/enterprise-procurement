package com.enterprise.procurement.request.application.identity;

import java.util.Optional;

/**
 * 用户资料查询端口。当前由本地测试用户实现，后续可替换为正式用户中心。
 */
public interface UserDirectory {
    Optional<UserAccount> findByAccount(String account);

    Optional<UserAccount> findById(Long userId);
}
