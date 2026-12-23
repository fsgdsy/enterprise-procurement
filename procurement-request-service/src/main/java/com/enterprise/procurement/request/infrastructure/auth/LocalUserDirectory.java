package com.enterprise.procurement.request.infrastructure.auth;

import com.enterprise.procurement.request.application.identity.Role;
import com.enterprise.procurement.request.application.identity.UserAccount;
import com.enterprise.procurement.request.application.identity.UserDirectory;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 开发阶段的内存测试用户数据，仅用于本地联调。
 * 密码均为 123456 的 BCrypt 哈希；正式环境需替换为真实用户资料实现。
 */
@Component
public class LocalUserDirectory implements UserDirectory {
    private static final String TEST_PASSWORD_HASH =
        "$2a$10$I1o0lmXm9u/DW0/FoqBuHeKav2yaFL3kxzBleLnGWE30YunXIpPZK";

    private final Map<Long, UserAccount> byId;
    private final Map<String, UserAccount> byAccount;

    public LocalUserDirectory() {
        UserAccount employee = new UserAccount(2001L, "zhangsan", TEST_PASSWORD_HASH, "张三",
            3001L, "研发部", Set.of(Role.EMPLOYEE));
        UserAccount approver = new UserAccount(2002L, "lisi", TEST_PASSWORD_HASH, "李主管",
            3001L, "研发部", Set.of(Role.APPROVER));
        UserAccount deptHead = new UserAccount(2003L, "wangwu", TEST_PASSWORD_HASH, "王部长",
            3001L, "研发部", Set.of(Role.APPROVER));
        UserAccount companyHead = new UserAccount(2004L, "zhaoliu", TEST_PASSWORD_HASH, "赵总",
            3000L, "公司管理层", Set.of(Role.APPROVER));
        this.byId = Map.of(employee.userId(), employee, approver.userId(), approver,
            deptHead.userId(), deptHead, companyHead.userId(), companyHead);
        this.byAccount = Map.of(employee.account(), employee, approver.account(), approver,
            deptHead.account(), deptHead, companyHead.account(), companyHead);
    }

    @Override
    public Optional<UserAccount> findByAccount(String account) {
        return Optional.ofNullable(byAccount.get(account));
    }

    @Override
    public Optional<UserAccount> findById(Long userId) {
        return Optional.ofNullable(byId.get(userId));
    }
}
