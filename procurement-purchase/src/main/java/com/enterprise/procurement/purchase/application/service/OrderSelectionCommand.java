package com.enterprise.procurement.purchase.application.service;

/** 创建订单时单个任务项的报价选择命令。 */
public record OrderSelectionCommand(Long purchaseTaskItemId, Long quotationItemId) {
}
