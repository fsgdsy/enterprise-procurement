package com.enterprise.procurement.request.infrastructure.messaging;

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

/** MQ 拓扑声明与消费端手动确认容器配置。 */
@Configuration
public class MessagingConfiguration {

    @Bean
    public TopicExchange procurementEventsExchange(
        @Value("${messaging.exchange:procurement.events}") String exchangeName) {
        return ExchangeBuilder.topicExchange(exchangeName).durable(true).build();
    }

    @Bean
    public DirectExchange procurementEventsDeadLetterExchange(
        @Value("${messaging.supplement-required.dead-letter-exchange:procurement.events.dlx}")
        String exchangeName) {
        return ExchangeBuilder.directExchange(exchangeName).durable(true).build();
    }

    @Bean
    public Queue supplementRequiredQueue(
        @Value("${messaging.supplement-required.queue:procurement.request.supplement-required}")
        String queueName,
        @Value("${messaging.supplement-required.dead-letter-exchange:procurement.events.dlx}")
        String deadLetterExchangeName,
        @Value("${messaging.supplement-required.dead-letter-routing-key:purchase.supplement.required.dlq}")
        String deadLetterRoutingKey) {
        return QueueBuilder.durable(queueName)
            .deadLetterExchange(deadLetterExchangeName)
            .deadLetterRoutingKey(deadLetterRoutingKey)
            .build();
    }

    @Bean
    public Binding supplementRequiredBinding(
        @Qualifier("supplementRequiredQueue") Queue queue,
        @Qualifier("procurementEventsExchange") TopicExchange exchange,
        @Value("${messaging.supplement-required.routing-key:purchase.supplement.required}")
        String routingKey) {
        return BindingBuilder.bind(queue).to(exchange).with(routingKey);
    }

    @Bean
    public Queue supplementRequiredDeadLetterQueue(
        @Value("${messaging.supplement-required.dead-letter-queue:procurement.request.supplement-required.dlq}")
        String queueName) {
        return QueueBuilder.durable(queueName).build();
    }

    @Bean
    public Binding supplementRequiredDeadLetterBinding(
        @Qualifier("supplementRequiredDeadLetterQueue") Queue queue,
        @Qualifier("procurementEventsDeadLetterExchange") DirectExchange exchange,
        @Value("${messaging.supplement-required.dead-letter-routing-key:purchase.supplement.required.dlq}")
        String routingKey) {
        return BindingBuilder.bind(queue).to(exchange).with(routingKey);
    }

    @Bean
    public SimpleRabbitListenerContainerFactory manualAckRabbitListenerContainerFactory(
        SimpleRabbitListenerContainerFactoryConfigurer configurer,
        ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        factory.setAcknowledgeMode(AcknowledgeMode.MANUAL);
        return factory;
    }
}
