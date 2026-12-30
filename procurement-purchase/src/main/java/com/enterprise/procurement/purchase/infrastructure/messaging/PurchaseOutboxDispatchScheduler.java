package com.enterprise.procurement.purchase.infrastructure.messaging;

import com.enterprise.procurement.purchase.application.service.PurchaseOutboxService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 定时触发采购本地消息发送任务，可通过配置关闭。 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "outbox.sender.enabled", havingValue = "true")
public class PurchaseOutboxDispatchScheduler {
    private static final Logger log = LoggerFactory.getLogger(PurchaseOutboxDispatchScheduler.class);

    private final PurchaseOutboxService purchaseOutboxService;

    /** 按固定延迟扫描并投递到期的采购本地消息。 */
    @Scheduled(fixedDelayString = "${outbox.sender.fixed-delay-ms:5000}")
    public void dispatch() {
        try {
            purchaseOutboxService.dispatchDue();
        } catch (RuntimeException exception) {
            log.error("扫描采购本地消息失败", exception);
        }
    }
}
