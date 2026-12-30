package com.enterprise.procurement.purchase.interfaces.controller;

import com.enterprise.procurement.common.api.ApiResponse;
import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.purchase.application.service.OrderFulfillmentService;
import com.enterprise.procurement.purchase.interfaces.dto.response.DeliveryCompletionResult;
import com.enterprise.procurement.purchase.interfaces.dto.response.OrderFulfillmentResult;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** 订单交付完成及履约汇总查询接口。 */
@RestController
@RequiredArgsConstructor
public class OrderFulfillmentController {
    private final OrderFulfillmentService orderFulfillmentService;

    /** 采购人员确认指定订单交付结束并写入财务通知事件。 */
    @PostMapping("/api/orders/{orderId}/delivery-completion")
    public ApiResponse<DeliveryCompletionResult> complete(@PathVariable Long orderId, CurrentUser currentUser) {
        OrderFulfillmentService.CompletionResult result = orderFulfillmentService.complete(orderId, currentUser);
        return ApiResponse.success(new DeliveryCompletionResult(result.orderId(), result.status().name(),
            result.deliveryCompletedAt()));
    }

    /** 财务按订单 ID 查询履约汇总事实。 */
    @GetMapping("/api/orders/{orderId}/fulfillment")
    public ApiResponse<OrderFulfillmentResult> fulfillment(@PathVariable Long orderId) {
        OrderFulfillmentService.FulfillmentResult result = orderFulfillmentService.queryFulfillment(orderId);
        return ApiResponse.success(new OrderFulfillmentResult(result.orderId(), result.orderNo(),
            result.purchaseTaskItemId(), result.supplierId(), result.supplierName(), result.orderedQuantity(),
            result.receivedQuantity(), result.qualifiedQuantity(), result.unqualifiedQuantity(),
            result.undeliveredQuantity(), result.deliveryCompletedAt()));
    }
}
