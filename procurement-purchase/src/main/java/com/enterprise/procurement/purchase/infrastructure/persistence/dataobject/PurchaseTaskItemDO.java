package com.enterprise.procurement.purchase.infrastructure.persistence.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

/** purchase_task_item 表的一行采购任务项记录。 */
@Data
@TableName("purchase_task_item")
public class PurchaseTaskItemDO {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long purchaseTaskId;
    private String itemName;
    private String specification;
    private BigDecimal quantity;
    private String unit;
    private LocalDateTime createdAt;
}
