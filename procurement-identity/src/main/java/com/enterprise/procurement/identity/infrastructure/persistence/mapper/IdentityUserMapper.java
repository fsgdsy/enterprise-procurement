package com.enterprise.procurement.identity.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprise.procurement.identity.infrastructure.persistence.dataobject.IdentityUserDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** identity_user 表的数据访问接口。 */
@Mapper
public interface IdentityUserMapper extends BaseMapper<IdentityUserDO> {

    /** 按登录账号查询用户记录，未找到时返回 null。 */
    @Select("SELECT * FROM identity_user WHERE account = #{account}")
    IdentityUserDO findByAccount(@Param("account") String account);

    /** 按用户 ID 查询用户记录，未找到时返回 null。 */
    @Select("SELECT * FROM identity_user WHERE id = #{userId}")
    IdentityUserDO findById(@Param("userId") Long userId);
}
