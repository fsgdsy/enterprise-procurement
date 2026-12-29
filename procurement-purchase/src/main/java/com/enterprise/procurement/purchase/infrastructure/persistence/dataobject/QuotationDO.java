package com.enterprise.procurement.purchase.infrastructure.persistence.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/** quotation 表的一行报价单记录。 */
@Data
@TableName("quotation")
public class QuotationDO {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long purchaseTaskId;
    private Long supplierId;
    private LocalDateTime quotedAt;
    private LocalDateTime validUntil;
    private LocalDateTime createdAt;
}
