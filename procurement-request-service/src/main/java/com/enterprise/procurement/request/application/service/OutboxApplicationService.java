package com.enterprise.procurement.request.application.service;

import com.enterprise.procurement.request.domain.model.OutboxMessage;
import com.enterprise.procurement.request.infrastructure.persistence.OutboxPersistence;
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

/** 审批通过后的本地消息写入与定时投递用例。 */
@Service
public class OutboxApplicationService {
    private static final Logger log = LoggerFactory.getLogger(OutboxApplicationService.class);
    private static final String APPROVED_EVENT_TYPE = "PurchaseRequestApproved";
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final JsonMapper PAYLOAD_JSON = JsonMapper.builder().build();

    private final OutboxPersistence outboxPersistence;
    private final MessagePublisher messagePublisher;
    private final int batchSize;
    private final int maxAttempts;
    private final long initialBackoffSeconds;
    private final long maxBackoffSeconds;

    public OutboxApplicationService(OutboxPersistence outboxPersistence,
                                    MessagePublisher messagePublisher,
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
        this.outboxPersistence = outboxPersistence;
        this.messagePublisher = messagePublisher;
        this.batchSize = batchSize;
        this.maxAttempts = maxAttempts;
        this.initialBackoffSeconds = initialBackoffSeconds;
        this.maxBackoffSeconds = maxBackoffSeconds;
    }

    @Transactional
    public void appendApproved(Long purchaseRequestId, int approvalRound, LocalDateTime occurredAt) {
        if (purchaseRequestId == null || purchaseRequestId <= 0) {
            throw new IllegalArgumentException("申请 ID 不合法");
        }
        if (approvalRound < 1) {
            throw new IllegalArgumentException("审批轮次必须从1开始");
        }
        if (occurredAt == null) {
            throw new IllegalArgumentException("事件发生时间不能为空");
        }
        String eventId = "evt_" + UUID.randomUUID().toString().replace("-", "");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("purchaseRequestId", purchaseRequestId);
        data.put("approvalRound", approvalRound);
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", eventId);
        envelope.put("eventType", APPROVED_EVENT_TYPE);
        envelope.put("occurredAt", occurredAt.toString());
        envelope.put("data", data);
        String payload = PAYLOAD_JSON.writeValueAsString(envelope);
        outboxPersistence.insert(OutboxMessage.pending(eventId, APPROVED_EVENT_TYPE, payload, occurredAt));
    }

    /** 扫描到期的 PENDING 消息并投递。查询与 MQ 投递不放在业务写事务内。 */
    public void dispatchDue() {
        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);
        List<OutboxMessage> due = outboxPersistence.findDuePending(now, batchSize);
        for (OutboxMessage message : due) {
            dispatchOne(message, now);
        }
    }

    private void dispatchOne(OutboxMessage message, LocalDateTime now) {
        try {
            messagePublisher.publish(message.eventId(), message.payload());
        } catch (RuntimeException exception) {
            log.warn("发送本地消息失败 eventId={}, retryCount={}", message.eventId(), message.retryCount(), exception);
            recordFailure(message, now);
            return;
        }
        try {
            outboxPersistence.markSent(message.id(), now);
        } catch (RuntimeException exception) {
            // 已经投递但标记失败时保持 PENDING，下一轮会以同一 eventId 重发，由消费方幂等处理。
            log.error("本地消息投递成功但标记 SENT 失败 eventId={}", message.eventId(), exception);
        }
    }

    private void recordFailure(OutboxMessage message, LocalDateTime now) {
        int nextRetryNumber = message.retryCount() + 1;
        try {
            if (nextRetryNumber >= maxAttempts) {
                OutboxMessage failed = message.markFailed(now);
                outboxPersistence.updateRetry(message.id(), message.retryCount(), failed);
                log.error("本地消息达到重试上限 eventId={}, attempts={}", message.eventId(), nextRetryNumber);
            } else {
                long delaySeconds = backoffSeconds(nextRetryNumber);
                OutboxMessage pending = message.scheduleRetry(now.plusSeconds(delaySeconds), now);
                outboxPersistence.updateRetry(message.id(), message.retryCount(), pending);
                log.warn("本地消息已安排重试 eventId={}, retryCount={}, nextRetryAt={}",
                    message.eventId(), pending.retryCount(), pending.nextRetryAt());
            }
        } catch (RuntimeException exception) {
            log.error("记录本地消息发送失败状态时出错 eventId={}", message.eventId(), exception);
        }
    }

    private long backoffSeconds(int retryNumber) {
        long delay = initialBackoffSeconds;
        for (int attempt = 1; attempt < retryNumber && delay < maxBackoffSeconds; attempt++) {
            delay = Math.min(maxBackoffSeconds, delay * 2);
        }
        return Math.min(maxBackoffSeconds, delay);
    }
}
