package com.enterprise.procurement.purchase.infrastructure.persistence.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/** purchase_task 表的一行采购任务记录。 */
@Data
@TableName("purchase_task")
public class PurchaseTaskDO {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long purchaseRequestId;
    private Integer approvalRound;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer version;
}
