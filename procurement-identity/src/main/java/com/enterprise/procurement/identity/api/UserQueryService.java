package com.enterprise.procurement.identity.api;

import java.util.Optional;

/** 向业务模块提供按用户 ID 查询当前用户身份的接口。 */
public interface UserQueryService {

    /** 按用户 ID 查询用户身份，未找到时返回空。 */
    Optional<CurrentUser> findById(Long userId);
}
