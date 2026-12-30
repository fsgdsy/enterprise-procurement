package com.enterprise.procurement.purchase.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/** 收货记录的验收记录领域对象，一条收货记录最多对应一条验收记录。 */
public record AcceptanceRecord(
    Long receiptRecordId,
    BigDecimal inspectedQuantity,
    BigDecimal unqualifiedQuantity,
    String reason,
    LocalDateTime acceptedAt,
    Long acceptedBy) {

    /** 校验验收数量、不合格数量、原因和验收人。 */
    public AcceptanceRecord {
        if (receiptRecordId == null || receiptRecordId <= 0) {
            throw new IllegalArgumentException("收货记录 ID 不合法");
        }
        if (inspectedQuantity == null || inspectedQuantity.signum() <= 0
            || inspectedQuantity.stripTrailingZeros().scale() > 3) {
            throw new IllegalArgumentException("验货数量必须大于0且小数位不超过3位");
        }
        if (unqualifiedQuantity == null || unqualifiedQuantity.signum() < 0
            || unqualifiedQuantity.stripTrailingZeros().scale() > 3) {
            throw new IllegalArgumentException("不合格数量不能小于0且小数位不超过3位");
        }
        try {
            inspectedQuantity = inspectedQuantity.setScale(3, RoundingMode.UNNECESSARY);
            unqualifiedQuantity = unqualifiedQuantity.setScale(3, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException("验收数量精度不合法", exception);
        }
        if (inspectedQuantity.precision() > 18 || unqualifiedQuantity.precision() > 18) {
            throw new IllegalArgumentException("验收数量超出 DECIMAL(18,3) 范围");
        }
        if (unqualifiedQuantity.compareTo(inspectedQuantity) > 0) {
            throw new IllegalArgumentException("不合格数量不能超过验货数量");
        }
        if (reason != null && reason.length() > 500) {
            throw new IllegalArgumentException("不合格原因不能超过500个字符");
        }
        if (acceptedAt == null) {
            throw new IllegalArgumentException("验收时间不能为空");
        }
        if (acceptedBy == null || acceptedBy <= 0) {
            throw new IllegalArgumentException("验收人不合法");
        }
    }
}
