package com.enterprise.procurement.purchase.infrastructure.persistence.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

/** acceptance_record 表的一行验收记录。 */
@Data
@TableName("acceptance_record")
public class AcceptanceRecordDO {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long receiptRecordId;
    private BigDecimal inspectedQuantity;
    private BigDecimal unqualifiedQuantity;
    private String reason;
    private LocalDateTime acceptedAt;
    private Long acceptedBy;
    private LocalDateTime createdAt;
}
