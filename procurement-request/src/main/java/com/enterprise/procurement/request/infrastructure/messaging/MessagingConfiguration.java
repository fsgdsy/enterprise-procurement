package com.enterprise.procurement.request.infrastructure.messaging;

import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 需求模块审批通过消息使用的事件主题交换机配置。 */
@Configuration
public class MessagingConfiguration {

    /** 声明需求模块发布事件使用的事件主题交换机。 */
    @Bean
    public TopicExchange procurementEventsExchange(
        @Value("${messaging.exchange:procurement.events}") String exchangeName) {
        return ExchangeBuilder.topicExchange(exchangeName).durable(true).build();
    }
}
