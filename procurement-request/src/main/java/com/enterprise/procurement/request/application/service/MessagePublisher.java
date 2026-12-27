package com.enterprise.procurement.request.application.service;

/** 应用层投递本地消息的端口，具体 MQ 实现位于基础设施层。 */
public interface MessagePublisher {
    void publish(String eventId, String payload);
}
