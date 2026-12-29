package com.enterprise.procurement.purchase.infrastructure.messaging;

import org.springframework.amqp.core.AcknowledgeMode;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.amqp.autoconfigure.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 采购模块审批通过消息的队列、死信和手动确认消费容器配置。 */
@Configuration
public class PurchaseMessagingConfiguration {

    /** 声明采购模块监听的事件主题交换机。 */
    @Bean
    public TopicExchange purchaseProcurementEventsExchange(
        @Value("${messaging.exchange:procurement.events}") String exchangeName) {
        return ExchangeBuilder.topicExchange(exchangeName).durable(true).build();
    }

    /** 声明采购模块消息使用的死信交换机。 */
    @Bean
    public DirectExchange purchaseProcurementEventsDeadLetterExchange(
        @Value("${messaging.purchase.request-approved.dead-letter-exchange:procurement.events.dlx}")
        String exchangeName) {
        return ExchangeBuilder.directExchange(exchangeName).durable(true).build();
    }

    /** 声明审批通过消息队列并绑定死信交换机。 */
    @Bean
    public Queue purchaseRequestApprovedQueue(
        @Value("${messaging.purchase.request-approved.queue:procurement.purchase.request-approved}")
        String queueName,
        @Value("${messaging.purchase.request-approved.dead-letter-exchange:procurement.events.dlx}")
        String deadLetterExchangeName,
        @Value("${messaging.purchase.request-approved.dead-letter-routing-key:purchase.request.approved.dlq}")
        String deadLetterRoutingKey) {
        return QueueBuilder.durable(queueName)
            .deadLetterExchange(deadLetterExchangeName)
            .deadLetterRoutingKey(deadLetterRoutingKey)
            .build();
    }

    /** 把审批通过消息队列绑定到事件主题交换机。 */
    @Bean
    public Binding purchaseRequestApprovedBinding(
        @Qualifier("purchaseRequestApprovedQueue") Queue queue,
        @Qualifier("purchaseProcurementEventsExchange") TopicExchange exchange,
        @Value("${messaging.purchase.request-approved.routing-key:purchase.request.approved}")
        String routingKey) {
        return BindingBuilder.bind(queue).to(exchange).with(routingKey);
    }

    /** 声明审批通过消息的死信队列。 */
    @Bean
    public Queue purchaseRequestApprovedDeadLetterQueue(
        @Value("${messaging.purchase.request-approved.dead-letter-queue:procurement.purchase.request-approved.dlq}")
        String queueName) {
        return QueueBuilder.durable(queueName).build();
    }

    /** 把审批通过消息死信队列绑定到死信交换机。 */
    @Bean
    public Binding purchaseRequestApprovedDeadLetterBinding(
        @Qualifier("purchaseRequestApprovedDeadLetterQueue") Queue queue,
        @Qualifier("purchaseProcurementEventsDeadLetterExchange") DirectExchange exchange,
        @Value("${messaging.purchase.request-approved.dead-letter-routing-key:purchase.request.approved.dlq}")
        String routingKey) {
        return BindingBuilder.bind(queue).to(exchange).with(routingKey);
    }

    /** 配置采购模块专用的手动确认监听容器工厂。 */
    @Bean
    public SimpleRabbitListenerContainerFactory purchaseManualAckRabbitListenerContainerFactory(
        SimpleRabbitListenerContainerFactoryConfigurer configurer,
        ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        factory.setAcknowledgeMode(AcknowledgeMode.MANUAL);
        return factory;
    }
}
