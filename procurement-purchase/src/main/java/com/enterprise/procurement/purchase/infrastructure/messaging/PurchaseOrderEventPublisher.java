package com.enterprise.procurement.purchase.infrastructure.messaging;

import java.nio.charset.StandardCharsets;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 把采购订单事件投递到 RabbitMQ 主题交换机。 */
@Component
public class PurchaseOrderEventPublisher {
    private final RabbitTemplate rabbitTemplate;
    private final String exchange;
    private final String deliveryCompletedRoutingKey;

    /** 注入 RabbitTemplate、交换机名和交付完成事件路由键。 */
    public PurchaseOrderEventPublisher(
        RabbitTemplate rabbitTemplate,
        @Value("${messaging.exchange:procurement.events}") String exchange,
        @Value("${messaging.purchase.order-delivery-completed.routing-key:purchase.order.delivery-completed}")
        String deliveryCompletedRoutingKey) {
        this.rabbitTemplate = rabbitTemplate;
        this.exchange = exchange;
        this.deliveryCompletedRoutingKey = deliveryCompletedRoutingKey;
    }

    /** 投递交付完成事件消息，消息 ID 使用事件 ID。 */
    public void publish(String eventId, String payload) {
        Message message = MessageBuilder.withBody(payload.getBytes(StandardCharsets.UTF_8))
            .setContentType(MessageProperties.CONTENT_TYPE_JSON)
            .setContentEncoding(StandardCharsets.UTF_8.name())
            .setMessageId(eventId)
            .build();
        rabbitTemplate.send(exchange, deliveryCompletedRoutingKey, message);
    }
}
