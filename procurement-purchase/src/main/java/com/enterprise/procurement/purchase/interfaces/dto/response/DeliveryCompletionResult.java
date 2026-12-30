package com.enterprise.procurement.purchase.interfaces.dto.response;

import java.time.LocalDateTime;

/** 确认订单交付结束接口的响应数据。 */
public record DeliveryCompletionResult(Long orderId, String status, LocalDateTime deliveryCompletedAt) {
}
