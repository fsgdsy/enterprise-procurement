package com.enterprise.procurement.purchase.domain.model;

import com.enterprise.procurement.purchase.domain.enums.ReceiptAcceptanceStatus;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/** 采购订单的收货记录领域对象，一条记录表示一次实际到货。 */
public record ReceiptRecord(
    Long purchaseOrderId,
    BigDecimal receivedQuantity,
    LocalDateTime receivedAt,
    Long receivedBy,
    boolean isLast,
    ReceiptAcceptanceStatus acceptanceStatus) {

    /** 校验收货数量、收货时间和登记人，并固定收货数量精度。 */
    public ReceiptRecord {
        if (purchaseOrderId == null || purchaseOrderId <= 0) {
            throw new IllegalArgumentException("采购订单 ID 不合法");
        }
        if (receivedQuantity == null || receivedQuantity.signum() <= 0
            || receivedQuantity.stripTrailingZeros().scale() > 3) {
            throw new IllegalArgumentException("收货数量必须大于0且小数位不超过3位");
        }
        try {
            receivedQuantity = receivedQuantity.setScale(3, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException("收货数量精度不合法", exception);
        }
        if (receivedQuantity.precision() > 18) {
            throw new IllegalArgumentException("收货数量超出 DECIMAL(18,3) 范围");
        }
        if (receivedAt == null) {
            throw new IllegalArgumentException("收货时间不能为空");
        }
        if (receivedBy == null || receivedBy <= 0) {
            throw new IllegalArgumentException("收货人不合法");
        }
        if (acceptanceStatus == null) {
            throw new IllegalArgumentException("验收状态不能为空");
        }
    }
}
