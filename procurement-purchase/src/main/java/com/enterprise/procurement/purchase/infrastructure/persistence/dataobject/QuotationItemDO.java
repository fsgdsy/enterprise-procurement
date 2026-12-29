package com.enterprise.procurement.purchase.infrastructure.persistence.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

/** quotation_item 表的一行报价明细记录。 */
@Data
@TableName("quotation_item")
public class QuotationItemDO {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long quotationId;
    private Long purchaseTaskItemId;
    private BigDecimal quotedQuantity;
    private BigDecimal unitPrice;
    private String deliveryTerms;
    private LocalDateTime createdAt;
}
