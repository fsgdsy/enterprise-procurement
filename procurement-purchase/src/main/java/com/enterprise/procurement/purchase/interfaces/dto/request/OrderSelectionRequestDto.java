package com.enterprise.procurement.purchase.interfaces.dto.request;

import com.enterprise.procurement.purchase.application.service.OrderSelectionCommand;

/** 创建订单请求中的单个任务项报价选择。 */
public record OrderSelectionRequestDto(Long purchaseTaskItemId, Long quotationItemId) {

    /** 把请求选择项转换成应用层命令。 */
    public OrderSelectionCommand toCommand() {
        return new OrderSelectionCommand(purchaseTaskItemId, quotationItemId);
    }
}
