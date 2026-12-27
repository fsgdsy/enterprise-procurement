package com.enterprise.procurement.request.infrastructure.messaging;

import com.enterprise.procurement.request.application.service.OutboxApplicationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 定时触发 Outbox 发送任务，可通过配置关闭。 */
@Component
@ConditionalOnProperty(name = "outbox.sender.enabled", havingValue = "true")
public class OutboxDispatchScheduler {
    private static final Logger log = LoggerFactory.getLogger(OutboxDispatchScheduler.class);

    private final OutboxApplicationService outboxApplicationService;

    public OutboxDispatchScheduler(OutboxApplicationService outboxApplicationService) {
        this.outboxApplicationService = outboxApplicationService;
    }

    @Scheduled(fixedDelayString = "${outbox.sender.fixed-delay-ms:5000}")
    public void dispatch() {
        try {
            outboxApplicationService.dispatchDue();
        } catch (RuntimeException exception) {
            log.error("扫描本地消息失败", exception);
        }
    }
}
