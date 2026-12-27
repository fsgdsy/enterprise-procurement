package com.enterprise.procurement.request.infrastructure.messaging;

import com.enterprise.procurement.request.application.service.MessagePublisher;
import java.nio.charset.StandardCharsets;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 把本地消息表中的事件载荷原样投递到 RabbitMQ 主题交换机。 */
@Component
public class RabbitMessagePublisher implements MessagePublisher {
    private final RabbitTemplate rabbitTemplate;
    private final String exchange;
    private final String approvedRoutingKey;

    public RabbitMessagePublisher(RabbitTemplate rabbitTemplate,
                                  @Value("${messaging.exchange:procurement.events}") String exchange,
                                  @Value("${messaging.approved-routing-key:purchase.request.approved}")
                                  String approvedRoutingKey) {
        this.rabbitTemplate = rabbitTemplate;
        this.exchange = exchange;
        this.approvedRoutingKey = approvedRoutingKey;
    }

    @Override
    public void publish(String eventId, String payload) {
        Message message = MessageBuilder.withBody(payload.getBytes(StandardCharsets.UTF_8))
            .setContentType(MessageProperties.CONTENT_TYPE_JSON)
            .setContentEncoding(StandardCharsets.UTF_8.name())
            .setMessageId(eventId)
            .build();
        rabbitTemplate.send(exchange, approvedRoutingKey, message);
    }
}
