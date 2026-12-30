package com.enterprise.procurement.purchase.infrastructure.persistence.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/** purchase_local_message 表的一行本地消息记录。 */
@Data
@TableName("purchase_local_message")
public class PurchaseLocalMessageDO {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String eventId;
    private String eventType;
    private String payload;
    private String sendStatus;
    private Integer retryCount;
    private LocalDateTime nextRetryAt;
    private LocalDateTime sentAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
