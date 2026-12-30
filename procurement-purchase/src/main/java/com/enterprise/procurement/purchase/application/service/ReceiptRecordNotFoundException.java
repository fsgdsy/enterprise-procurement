package com.enterprise.procurement.purchase.application.service;

/** 收货记录不存在异常。 */
public class ReceiptRecordNotFoundException extends RuntimeException {

    /** 使用固定提示信息构造异常。 */
    public ReceiptRecordNotFoundException() {
        super("收货记录不存在");
    }
}
