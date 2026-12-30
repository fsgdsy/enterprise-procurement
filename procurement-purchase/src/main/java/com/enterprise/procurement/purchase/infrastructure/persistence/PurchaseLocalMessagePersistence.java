package com.enterprise.procurement.purchase.infrastructure.persistence;

import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.PurchaseLocalMessageDO;
import com.enterprise.procurement.purchase.infrastructure.persistence.mapper.PurchaseLocalMessageMapper;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 采购本地消息表的数据库持久化操作。 */
@Repository
@RequiredArgsConstructor
public class PurchaseLocalMessagePersistence {
    private final PurchaseLocalMessageMapper purchaseLocalMessageMapper;

    /** 插入一条待发送的本地消息。 */
    @Transactional
    public void insert(String eventId, String eventType, String payload, LocalDateTime now) {
        PurchaseLocalMessageDO row = new PurchaseLocalMessageDO();
        row.setEventId(eventId);
        row.setEventType(eventType);
        row.setPayload(payload);
        row.setSendStatus("PENDING");
        row.setRetryCount(0);
        row.setNextRetryAt(null);
        row.setSentAt(null);
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        purchaseLocalMessageMapper.insert(row);
    }

    /** 查询已到发送时间的待发送消息。 */
    @Transactional(readOnly = true)
    public List<PendingMessage> findDuePending(LocalDateTime now, int limit) {
        return purchaseLocalMessageMapper.findDuePending(now, limit).stream()
            .map(row -> new PendingMessage(row.getId(), row.getEventId(), row.getEventType(),
                row.getPayload(), row.getRetryCount()))
            .toList();
    }

    /** 仅当消息仍待发送时标记为已发送。 */
    @Transactional
    public boolean markSent(Long id, LocalDateTime now) {
        return purchaseLocalMessageMapper.markSent(id, now) == 1;
    }

    /** 按旧重试次数更新发送状态、重试次数和下次重试时间。 */
    @Transactional
    public boolean updateRetry(Long id, int expectedRetryCount, String status, int newRetryCount,
                               LocalDateTime nextRetryAt, LocalDateTime now) {
        return purchaseLocalMessageMapper.updateRetry(id, expectedRetryCount, status,
            newRetryCount, nextRetryAt, now) == 1;
    }

    /** 待发送本地消息的只读视图。 */
    public record PendingMessage(Long id, String eventId, String eventType, String payload, int retryCount) {
    }
}
