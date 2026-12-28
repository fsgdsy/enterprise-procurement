package com.enterprise.procurement.identity.infrastructure.persistence.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/** identity_user 表的一行用户记录。 */
@Data
@TableName("identity_user")
public class IdentityUserDO {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String account;
    private String password;
    private String username;
    private String roleCode;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
