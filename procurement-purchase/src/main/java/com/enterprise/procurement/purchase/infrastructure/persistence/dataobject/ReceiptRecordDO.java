package com.enterprise.procurement.purchase.infrastructure.persistence.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

/** receipt_record 表的一行收货记录。 */
@Data
@TableName("receipt_record")
public class ReceiptRecordDO {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long purchaseOrderId;
    private BigDecimal receivedQuantity;
    private LocalDateTime receivedAt;
    private Long receivedBy;
    @TableField("is_last")
    private Boolean isLast;
    private String acceptanceStatus;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
