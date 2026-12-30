package com.enterprise.procurement.purchase.application.service;

/** 采购订单不存在异常。 */
public class PurchaseOrderNotFoundException extends RuntimeException {

    /** 使用固定提示信息构造异常。 */
    public PurchaseOrderNotFoundException() {
        super("采购订单不存在");
    }
}
