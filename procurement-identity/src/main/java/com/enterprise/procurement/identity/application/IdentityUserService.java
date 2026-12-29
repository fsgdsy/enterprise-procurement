package com.enterprise.procurement.identity.application;

import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.identity.api.UserQueryService;
import com.enterprise.procurement.identity.domain.model.UserAccount;
import com.enterprise.procurement.identity.infrastructure.persistence.IdentityUserRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** 用户身份查询服务，按用户 ID 把账号信息组装成 CurrentUser。 */
@Service
@RequiredArgsConstructor
public class IdentityUserService implements UserQueryService {
    private final IdentityUserRepository identityUserRepository;

    /** 按用户 ID 查询用户身份，用户不存在时返回空。 */
    @Override
    public Optional<CurrentUser> findById(Long userId) {
        Optional<UserAccount> found = identityUserRepository.findById(userId);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        UserAccount user = found.get();
        return Optional.of(new CurrentUser(user.userId(), user.username(), user.role()));
    }
}
