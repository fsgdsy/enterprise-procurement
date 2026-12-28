package com.enterprise.procurement.identity.infrastructure.persistence;

import com.enterprise.procurement.identity.api.Role;
import com.enterprise.procurement.identity.domain.model.UserAccount;
import com.enterprise.procurement.identity.domain.repository.UserAccountRepository;
import com.enterprise.procurement.identity.infrastructure.persistence.dataobject.IdentityUserDO;
import com.enterprise.procurement.identity.infrastructure.persistence.mapper.IdentityUserMapper;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/** 用户账号仓储的数据库实现，把 identity_user 记录转换成领域用户对象。 */
@Repository
@RequiredArgsConstructor
public class IdentityUserRepository implements UserAccountRepository {
    private final IdentityUserMapper identityUserMapper;

    /** 按登录账号查询用户，未找到时返回空。 */
    @Override
    public Optional<UserAccount> findByAccount(String account) {
        return toUserAccount(identityUserMapper.findByAccount(account));
    }

    /** 按用户 ID 查询用户，未找到时返回空。 */
    @Override
    public Optional<UserAccount> findById(Long userId) {
        return toUserAccount(identityUserMapper.findById(userId));
    }

    /** 把数据库记录转换成领域用户对象，记录为空时返回空。 */
    private Optional<UserAccount> toUserAccount(IdentityUserDO row) {
        if (row == null) {
            return Optional.empty();
        }
        UserAccount user = new UserAccount(row.getId(), row.getAccount(), row.getPassword(),
            row.getUsername(), Role.valueOf(row.getRoleCode()));
        return Optional.of(user);
    }
}
