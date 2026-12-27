package com.enterprise.procurement.request.infrastructure.persistence;

import com.enterprise.procurement.request.domain.enums.MessageSendStatus;
import com.enterprise.procurement.request.domain.model.OutboxMessage;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.LocalMessageDO;
import com.enterprise.procurement.request.infrastructure.persistence.mapper.LocalMessageMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class OutboxPersistence {
    private final LocalMessageMapper messages;

    public OutboxPersistence(LocalMessageMapper messages) {
        this.messages = messages;
    }

    @Transactional
    public void insert(OutboxMessage message) {
        LocalMessageDO row = new LocalMessageDO();
        row.setEventId(message.eventId());
        row.setEventType(message.eventType());
        row.setPayload(message.payload());
        row.setSendStatus(message.status().name());
        row.setRetryCount(message.retryCount());
        row.setNextRetryAt(message.nextRetryAt());
        row.setSentAt(message.sentAt());
        row.setCreatedAt(message.createdAt());
        row.setUpdatedAt(message.updatedAt());
        messages.insert(row);
    }

    @Transactional(readOnly = true)
    public List<OutboxMessage> findDuePending(LocalDateTime now, int limit) {
        return messages.findDuePending(now, limit).stream().map(OutboxPersistence::toDomain).toList();
    }

    @Transactional
    public void markSent(Long id, LocalDateTime now) {
        if (messages.markSent(id, now) != 1) {
            throw new RequestWriteConflictException();
        }
    }

    @Transactional
    public void updateRetry(Long id, int expectedRetryCount, OutboxMessage updated) {
        if (messages.updateRetry(id, expectedRetryCount, updated.status().name(),
            updated.retryCount(), updated.nextRetryAt(), updated.updatedAt()) != 1) {
            throw new RequestWriteConflictException();
        }
    }

    private static OutboxMessage toDomain(LocalMessageDO row) {
        return new OutboxMessage(row.getId(), row.getEventId(), row.getEventType(), row.getPayload(),
            MessageSendStatus.valueOf(row.getSendStatus()), row.getRetryCount(), row.getNextRetryAt(),
            row.getSentAt(), row.getCreatedAt(), row.getUpdatedAt());
    }
}
