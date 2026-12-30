package com.enterprise.procurement.purchase.interfaces.controller;

import com.enterprise.procurement.common.api.ApiResponse;
import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.purchase.application.service.OrderCreationResult;
import com.enterprise.procurement.purchase.application.service.OrderCreationService;
import com.enterprise.procurement.purchase.interfaces.dto.request.CreateOrdersRequestDto;
import com.enterprise.procurement.purchase.interfaces.dto.response.CreateOrdersResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 采购任务创建订单接口。 */
@RestController
@RequestMapping("/api/procurement-tasks/{taskId}/orders")
@RequiredArgsConstructor
public class PurchaseOrderController {
    private final OrderCreationService orderCreationService;

    /** 为任务全部任务项提交报价选择并一次性创建订单。 */
    @PostMapping
    public ApiResponse<CreateOrdersResult> create(@PathVariable Long taskId,
                                                  @RequestBody CreateOrdersRequestDto request,
                                                  CurrentUser currentUser) {
        OrderCreationResult result = orderCreationService.create(taskId, request.toCommands(), currentUser);
        return ApiResponse.success(toResult(result));
    }

    /** 把应用层创建结果转换成对外响应。 */
    private static CreateOrdersResult toResult(OrderCreationResult result) {
        List<CreateOrdersResult.OrderResult> orders = result.orders().stream()
            .map(order -> new CreateOrdersResult.OrderResult(order.orderId(), order.orderNo(),
                order.purchaseTaskItemId(), order.quotationItemId(), order.supplierId(), order.supplierName(),
                order.orderedQuantity(), order.unitPrice(), order.status()))
            .toList();
        return new CreateOrdersResult(result.taskId(), result.status(), orders);
    }
}
