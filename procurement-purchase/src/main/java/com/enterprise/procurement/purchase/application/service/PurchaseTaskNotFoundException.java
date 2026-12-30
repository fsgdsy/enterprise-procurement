package com.enterprise.procurement.purchase.application.service;

/** 采购任务不存在时抛出的模块内业务异常。 */
public class PurchaseTaskNotFoundException extends RuntimeException {
    /** 使用固定提示创建采购任务不存在异常。 */
    public PurchaseTaskNotFoundException() {
        super("采购任务不存在");
    }
}
