package com.enterprise.procurement.purchase.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** 采购任务项领域对象，业务字段和校验规则与需求申请明细保持一致。 */
public record PurchaseTaskItem(String itemName, String specification, BigDecimal quantity, String unit) {

    /** 校验任务项字段并固定数量精度。 */
    public PurchaseTaskItem {
        if (itemName == null || itemName.isBlank() || itemName.length() > 128) {
            throw new IllegalArgumentException("物品名称不能为空且不能超过128个字符");
        }
        if (specification != null && specification.length() > 255) {
            throw new IllegalArgumentException("规格不能超过255个字符");
        }
        if (unit == null || unit.isBlank() || unit.length() > 32) {
            throw new IllegalArgumentException("计量单位不能为空且不能超过32个字符");
        }
        if (quantity == null || quantity.signum() <= 0 || quantity.stripTrailingZeros().scale() > 3) {
            throw new IllegalArgumentException("数量必须大于0且小数位不超过3位");
        }
        try {
            quantity = quantity.setScale(3, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException("数量精度不合法", exception);
        }
        if (quantity.precision() > 18) {
            throw new IllegalArgumentException("数量超出 DECIMAL(18,3) 范围");
        }
    }
}
