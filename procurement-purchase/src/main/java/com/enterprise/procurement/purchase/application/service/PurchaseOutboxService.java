package com.enterprise.procurement.purchase.application.service;

import com.enterprise.procurement.purchase.infrastructure.messaging.PurchaseOrderEventPublisher;
import com.enterprise.procurement.purchase.infrastructure.persistence.PurchaseLocalMessagePersistence;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** 采购本地消息写入及定时投递用例，用于可靠通知财务。 */
@Service
public class PurchaseOutboxService {
    private static final Logger log = LoggerFactory.getLogger(PurchaseOutboxService.class);
    private static final String DELIVERY_COMPLETED_EVENT_TYPE = "PurchaseOrderDeliveryCompleted";
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final JsonMapper PAYLOAD_JSON = JsonMapper.builder().build();

    private final PurchaseLocalMessagePersistence messagePersistence;
    private final PurchaseOrderEventPublisher eventPublisher;
    private final int batchSize;
    private final int maxAttempts;
    private final long initialBackoffSeconds;
    private final long maxBackoffSeconds;

    /** 注入本地消息持久化、事件发布器和投递重试参数。 */
    public PurchaseOutboxService(
        PurchaseLocalMessagePersistence messagePersistence,
        PurchaseOrderEventPublisher eventPublisher,
        @Value("${outbox.sender.batch-size:20}") int batchSize,
        @Value("${outbox.sender.max-attempts:5}") int maxAttempts,
        @Value("${outbox.sender.initial-backoff-seconds:30}") long initialBackoffSeconds,
        @Value("${outbox.sender.max-backoff-seconds:600}") long maxBackoffSeconds) {
        if (batchSize < 1) {
            throw new IllegalStateException("outbox.sender.batch-size 必须大于 0");
        }
        if (maxAttempts < 1) {
            throw new IllegalStateException("outbox.sender.max-attempts 必须大于 0");
        }
        if (initialBackoffSeconds < 1 || maxBackoffSeconds < initialBackoffSeconds) {
            throw new IllegalStateException("outbox.sender 退避时间配置不合法");
        }
        this.messagePersistence = messagePersistence;
        this.eventPublisher = eventPublisher;
        this.batchSize = batchSize;
        this.maxAttempts = maxAttempts;
        this.initialBackoffSeconds = initialBackoffSeconds;
        this.maxBackoffSeconds = maxBackoffSeconds;
    }

    /** 在业务事务中写入订单交付完成事件，事件载荷只包含订单 ID。 */
    @Transactional
    public void appendDeliveryCompleted(Long orderId, LocalDateTime occurredAt) {
        if (orderId == null || orderId <= 0) {
            throw new IllegalArgumentException("采购订单 ID 不合法");
        }
        if (occurredAt == null) {
            throw new IllegalArgumentException("事件发生时间不能为空");
        }
        String eventId = "evt_" + UUID.randomUUID().toString().replace("-", "");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("orderId", orderId);
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", eventId);
        envelope.put("eventType", DELIVERY_COMPLETED_EVENT_TYPE);
        envelope.put("occurredAt", occurredAt.toString());
        envelope.put("data", data);
        String payload = PAYLOAD_JSON.writeValueAsString(envelope);
        messagePersistence.insert(eventId, DELIVERY_COMPLETED_EVENT_TYPE, payload, occurredAt);
    }

    /** 扫描到期本地消息并投递，失败时记录重试或标记失败。 */
    public void dispatchDue() {
        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);
        List<PurchaseLocalMessagePersistence.PendingMessage> due = messagePersistence.findDuePending(now, batchSize);
        for (PurchaseLocalMessagePersistence.PendingMessage message : due) {
            dispatchOne(message, now);
        }
    }

    /** 投递单条消息并更新发送结果。 */
    private void dispatchOne(PurchaseLocalMessagePersistence.PendingMessage message, LocalDateTime now) {
        try {
            eventPublisher.publish(message.eventId(), message.payload());
        } catch (RuntimeException exception) {
            log.warn("发送采购本地消息失败 eventId={}, retryCount={}",
                message.eventId(), message.retryCount(), exception);
            recordFailure(message, now);
            return;
        }
        try {
            messagePersistence.markSent(message.id(), now);
        } catch (RuntimeException exception) {
            // 已投递但标记失败时保持 PENDING，下一轮会以同一事件 ID 重发，由消费方幂等处理。
            log.error("采购本地消息投递成功但标记 SENT 失败 eventId={}", message.eventId(), exception);
        }
    }

    /** 记录单条消息发送失败后的重试时间或最终失败状态。 */
    private void recordFailure(PurchaseLocalMessagePersistence.PendingMessage message, LocalDateTime now) {
        int nextRetryNumber = message.retryCount() + 1;
        try {
            if (nextRetryNumber >= maxAttempts) {
                messagePersistence.updateRetry(message.id(), message.retryCount(), "FAILED",
                    nextRetryNumber, null, now);
                log.error("采购本地消息达到重试上限 eventId={}, attempts={}", message.eventId(), nextRetryNumber);
            } else {
                long delaySeconds = backoffSeconds(nextRetryNumber);
                messagePersistence.updateRetry(message.id(), message.retryCount(), "PENDING",
                    nextRetryNumber, now.plusSeconds(delaySeconds), now);
                log.warn("采购本地消息已安排重试 eventId={}, retryCount={}", message.eventId(), nextRetryNumber);
            }
        } catch (RuntimeException exception) {
            log.error("记录采购本地消息发送失败状态时出错 eventId={}", message.eventId(), exception);
        }
    }

    /** 计算第 N 次失败后的指数退避秒数，并限制在上限内。 */
    private long backoffSeconds(int retryNumber) {
        long delay = initialBackoffSeconds;
        for (int attempt = 1; attempt < retryNumber && delay < maxBackoffSeconds; attempt++) {
            delay = Math.min(maxBackoffSeconds, delay * 2);
        }
        return Math.min(maxBackoffSeconds, delay);
    }
}
