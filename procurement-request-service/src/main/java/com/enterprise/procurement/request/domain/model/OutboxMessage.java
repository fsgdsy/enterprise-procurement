package com.enterprise.procurement.request.domain.model;

import com.enterprise.procurement.request.domain.enums.MessageSendStatus;
import java.time.LocalDateTime;

/** 本地消息表中的一条待发送或已发送事件记录。 */
public record OutboxMessage(
    Long id,
    String eventId,
    String eventType,
    String payload,
    MessageSendStatus status,
    int retryCount,
    LocalDateTime nextRetryAt,
    LocalDateTime sentAt,
    LocalDateTime createdAt,
    LocalDateTime updatedAt) {

    public OutboxMessage {
        if (eventId == null || eventId.isBlank() || eventId.length() > 64) {
            throw new IllegalArgumentException("事件 ID 不能为空且不能超过64个字符");
        }
        if (eventType == null || eventType.isBlank() || eventType.length() > 64) {
            throw new IllegalArgumentException("事件类型不能为空且不能超过64个字符");
        }
        if (payload == null || payload.isBlank()) {
            throw new IllegalArgumentException("消息载荷不能为空");
        }
        if (status == null) {
            throw new IllegalArgumentException("发送状态不能为空");
        }
        if (retryCount < 0) {
            throw new IllegalArgumentException("重试次数不能为负数");
        }
        if (createdAt == null || updatedAt == null) {
            throw new IllegalArgumentException("创建时间和更新时间不能为空");
        }
        if (status == MessageSendStatus.SENT && sentAt == null) {
            throw new IllegalArgumentException("已发送消息必须有发送时间");
        }
        if (status != MessageSendStatus.SENT && sentAt != null) {
            throw new IllegalArgumentException("未发送成功的消息不能有发送时间");
        }
        if (status != MessageSendStatus.PENDING && nextRetryAt != null) {
            throw new IllegalArgumentException("已结束的消息不能有待重试时间");
        }
    }

    public static OutboxMessage pending(String eventId, String eventType, String payload, LocalDateTime now) {
        if (now == null) {
            throw new IllegalArgumentException("创建时间不能为空");
        }
        return new OutboxMessage(null, eventId, eventType, payload, MessageSendStatus.PENDING, 0, null, null, now, now);
    }

    public OutboxMessage markSent(LocalDateTime now) {
        requirePending(now);
        return new OutboxMessage(id, eventId, eventType, payload, MessageSendStatus.SENT,
            retryCount, null, now, createdAt, now);
    }

    public OutboxMessage scheduleRetry(LocalDateTime nextRetryAt, LocalDateTime now) {
        requirePending(now);
        if (nextRetryAt == null || !nextRetryAt.isAfter(now)) {
            throw new IllegalArgumentException("下次重试时间必须晚于当前时间");
        }
        return new OutboxMessage(id, eventId, eventType, payload, MessageSendStatus.PENDING,
            retryCount + 1, nextRetryAt, null, createdAt, now);
    }

    public OutboxMessage markFailed(LocalDateTime now) {
        requirePending(now);
        return new OutboxMessage(id, eventId, eventType, payload, MessageSendStatus.FAILED,
            retryCount + 1, null, null, createdAt, now);
    }

    private void requirePending(LocalDateTime now) {
        if (status != MessageSendStatus.PENDING) {
            throw new IllegalStateException("只有待发送消息可以变更状态");
        }
        if (now == null) {
            throw new IllegalArgumentException("更新时间不能为空");
        }
    }
}
