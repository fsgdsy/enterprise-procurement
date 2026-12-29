package com.enterprise.procurement.purchase.application.service;

/** 报价录入时采购任务不存在。 */
public class QuotationTaskNotFoundException extends RuntimeException {
    /** 使用固定提示创建任务不存在异常。 */
    public QuotationTaskNotFoundException() {
        super("采购任务不存在");
    }
}
