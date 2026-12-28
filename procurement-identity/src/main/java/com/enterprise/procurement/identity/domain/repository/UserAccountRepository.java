package com.enterprise.procurement.identity.domain.repository;

import com.enterprise.procurement.identity.domain.model.UserAccount;
import java.util.Optional;

/** 用户账号的仓储接口，业务层通过它查询用户。 */
public interface UserAccountRepository {

    /** 按登录账号查询用户，未找到时返回空。 */
    Optional<UserAccount> findByAccount(String account);

    /** 按用户 ID 查询用户，未找到时返回空。 */
    Optional<UserAccount> findById(Long userId);
}
