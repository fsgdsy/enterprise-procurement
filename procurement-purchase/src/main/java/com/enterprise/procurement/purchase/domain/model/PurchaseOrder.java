package com.enterprise.procurement.purchase.domain.model;

import com.enterprise.procurement.purchase.domain.enums.PurchaseOrderStatus;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** 采购订单领域对象，一个采购任务项对应一笔仅属于一家供应商的订单。 */
public record PurchaseOrder(
    Long purchaseTaskId,
    Long purchaseTaskItemId,
    Long quotationItemId,
    Long supplierId,
    String supplierName,
    String orderNo,
    BigDecimal orderedQuantity,
    BigDecimal unitPrice,
    PurchaseOrderStatus status) {

    /** 校验订单字段并固定订购数量与单价的精度。 */
    public PurchaseOrder {
        if (purchaseTaskId == null || purchaseTaskId <= 0) {
            throw new IllegalArgumentException("采购任务 ID 不合法");
        }
        if (purchaseTaskItemId == null || purchaseTaskItemId <= 0) {
            throw new IllegalArgumentException("采购任务项 ID 不合法");
        }
        if (quotationItemId == null || quotationItemId <= 0) {
            throw new IllegalArgumentException("报价明细 ID 不合法");
        }
        if (supplierId == null || supplierId <= 0) {
            throw new IllegalArgumentException("供应商 ID 不合法");
        }
        if (supplierName == null || supplierName.isBlank() || supplierName.length() > 128) {
            throw new IllegalArgumentException("供应商名称不能为空且不能超过128个字符");
        }
        if (orderNo == null || orderNo.isBlank() || orderNo.length() > 64) {
            throw new IllegalArgumentException("订单号不能为空且不能超过64个字符");
        }
        if (orderedQuantity == null || orderedQuantity.signum() <= 0
            || orderedQuantity.stripTrailingZeros().scale() > 3) {
            throw new IllegalArgumentException("订购数量必须大于0且小数位不超过3位");
        }
        try {
            orderedQuantity = orderedQuantity.setScale(3, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException("订购数量精度不合法", exception);
        }
        if (orderedQuantity.precision() > 18) {
            throw new IllegalArgumentException("订购数量超出 DECIMAL(18,3) 范围");
        }
        if (unitPrice == null || unitPrice.signum() <= 0 || unitPrice.stripTrailingZeros().scale() > 2) {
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
        if (status == null) {
            throw new IllegalArgumentException("订单状态不能为空");
        }
    }
}
