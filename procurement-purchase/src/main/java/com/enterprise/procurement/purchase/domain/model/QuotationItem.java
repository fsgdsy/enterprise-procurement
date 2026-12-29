package com.enterprise.procurement.purchase.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** 报价明细领域对象，关联一个采购任务项并记录报价数量和单价。 */
public record QuotationItem(
    Long purchaseTaskItemId,
    BigDecimal quotedQuantity,
    BigDecimal unitPrice,
    String deliveryTerms) {

    /** 校验报价明细字段并固定数量和单价的精度。 */
    public QuotationItem {
        if (purchaseTaskItemId == null || purchaseTaskItemId <= 0) {
            throw new IllegalArgumentException("采购任务项 ID 不合法");
        }
        if (quotedQuantity == null || quotedQuantity.signum() <= 0
            || quotedQuantity.stripTrailingZeros().scale() > 3) {
            throw new IllegalArgumentException("报价数量必须大于0且小数位不超过3位");
        }
        try {
            quotedQuantity = quotedQuantity.setScale(3, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException("报价数量精度不合法", exception);
        }
        if (quotedQuantity.precision() > 18) {
            throw new IllegalArgumentException("报价数量超出 DECIMAL(18,3) 范围");
        }
        if (unitPrice == null || unitPrice.signum() <= 0
            || unitPrice.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("单价必须大于0且小数位不超过2位");
        }
        try {
            unitPrice = unitPrice.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException("单价精度不合法", exception);
        }
        if (unitPrice.precision() > 18) {
            throw new IllegalArgumentException("单价超出 DECIMAL(18,2) 范围");
        }
        if (deliveryTerms != null && deliveryTerms.length() > 255) {
            throw new IllegalArgumentException("交货条款不能超过255个字符");
        }
    }
}
