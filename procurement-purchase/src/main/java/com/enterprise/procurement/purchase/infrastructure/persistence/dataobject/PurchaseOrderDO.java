package com.enterprise.procurement.purchase.infrastructure.persistence.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

/** purchase_order 表的一行采购订单记录。 */
@Data
@TableName("purchase_order")
public class PurchaseOrderDO {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long purchaseTaskId;
    private Long purchaseTaskItemId;
    private Long quotationItemId;
    private Long supplierId;
    private String supplierName;
    private String orderNo;
    private BigDecimal orderedQuantity;
    private BigDecimal unitPrice;
    private String status;
    private LocalDateTime deliveryCompletedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Integer version;
}
