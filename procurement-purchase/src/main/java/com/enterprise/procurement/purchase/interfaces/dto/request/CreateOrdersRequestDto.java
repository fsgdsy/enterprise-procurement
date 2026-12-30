package com.enterprise.procurement.purchase.interfaces.dto.request;

import com.enterprise.procurement.purchase.application.service.OrderSelectionCommand;
import java.util.List;
import java.util.Objects;

/** 创建订单请求体，包含任务全部任务项的报价选择列表。 */
public record CreateOrdersRequestDto(List<OrderSelectionRequestDto> selections) {

    /** 把请求体中的选择列表转换成应用层命令列表。 */
    public List<OrderSelectionCommand> toCommands() {
        if (selections == null || selections.isEmpty() || selections.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("订单选择项不能为空");
        }
        return selections.stream().map(OrderSelectionRequestDto::toCommand).toList();
    }
}
