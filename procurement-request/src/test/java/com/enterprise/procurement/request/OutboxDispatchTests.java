package com.enterprise.procurement.request;

import com.enterprise.procurement.request.application.service.MessagePublisher;
import com.enterprise.procurement.request.application.service.OutboxApplicationService;
import com.enterprise.procurement.request.domain.model.OutboxMessage;
import com.enterprise.procurement.request.infrastructure.persistence.OutboxPersistence;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.jdbc.Sql;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:outboxDispatch;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.flyway.enabled=false", "spring.cloud.nacos.discovery.enabled=false",
    "spring.cloud.discovery.enabled=false",
    "outbox.sender.enabled=false",
    "messaging.supplement-required.listener-auto-startup=false"
})
@Sql("/request-test-schema.sql")
class OutboxDispatchTests {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    @Autowired OutboxApplicationService outboxApplicationService;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean MessagePublisher messagePublisher;
    @MockitoSpyBean OutboxPersistence outboxPersistence;

    @BeforeEach
    void setUp() {
        jdbc.update("DELETE FROM request_local_message");
    }

    @Test
    void dispatchMarksDuePendingMessageAsSent() {
        String eventId = "evt_dispatch_success";
        String payload = "{\"eventId\":\"evt_dispatch_success\"}";
        insertPending(eventId, payload);

        outboxApplicationService.dispatchDue();

        verify(messagePublisher).publish(eventId, payload);
        Map<String, Object> row = row(eventId);
        assertEquals("SENT", row.get("send_status"));
        assertEquals(0, ((Number) row.get("retry_count")).intValue());
        assertNotNull(row.get("sent_at"));
        assertNull(row.get("next_retry_at"));
    }

    @Test
    void failedPublishSchedulesExponentialRetryAndSkipsUntilDue() {
        String eventId = "evt_dispatch_retry";
        String payload = "{\"eventId\":\"evt_dispatch_retry\"}";
        insertPending(eventId, payload);
        doThrow(new RuntimeException("模拟 MQ 不可用"))
            .when(messagePublisher).publish(anyString(), anyString());

        LocalDateTime beforeFirst = LocalDateTime.now(BUSINESS_ZONE);
        outboxApplicationService.dispatchDue();
        LocalDateTime afterFirst = LocalDateTime.now(BUSINESS_ZONE);

        verify(messagePublisher, times(1)).publish(eventId, payload);
        Map<String, Object> afterFirstFailure = row(eventId);
        assertEquals("PENDING", afterFirstFailure.get("send_status"));
        assertEquals(1, ((Number) afterFirstFailure.get("retry_count")).intValue());
        assertNull(afterFirstFailure.get("sent_at"));
        LocalDateTime firstRetryAt = toLocalDateTime(afterFirstFailure.get("next_retry_at"));
        assertNotNull(firstRetryAt);
        assertFalse(firstRetryAt.isBefore(beforeFirst.plusSeconds(29)));
        assertFalse(firstRetryAt.isAfter(afterFirst.plusSeconds(31)));

        // 未到下次重试时间时不会被再次扫描投递。
        outboxApplicationService.dispatchDue();
        verify(messagePublisher, times(1)).publish(eventId, payload);

        // 到达重试时间后再次失败，退避时间翻倍。
        setNextRetryAt(eventId, LocalDateTime.now(BUSINESS_ZONE).minusSeconds(1));
        LocalDateTime beforeSecond = LocalDateTime.now(BUSINESS_ZONE);
        outboxApplicationService.dispatchDue();
        LocalDateTime afterSecond = LocalDateTime.now(BUSINESS_ZONE);

        verify(messagePublisher, times(2)).publish(eventId, payload);
        Map<String, Object> afterSecondFailure = row(eventId);
        assertEquals("PENDING", afterSecondFailure.get("send_status"));
        assertEquals(2, ((Number) afterSecondFailure.get("retry_count")).intValue());
        LocalDateTime secondRetryAt = toLocalDateTime(afterSecondFailure.get("next_retry_at"));
        assertNotNull(secondRetryAt);
        assertFalse(secondRetryAt.isBefore(beforeSecond.plusSeconds(59)));
        assertFalse(secondRetryAt.isAfter(afterSecond.plusSeconds(61)));

        // 重试成功则转为 SENT，并保留已发生的重试次数。
        setNextRetryAt(eventId, LocalDateTime.now(BUSINESS_ZONE).minusSeconds(1));
        doNothing().when(messagePublisher).publish(anyString(), anyString());
        outboxApplicationService.dispatchDue();

        verify(messagePublisher, times(3)).publish(eventId, payload);
        Map<String, Object> afterSuccess = row(eventId);
        assertEquals("SENT", afterSuccess.get("send_status"));
        assertEquals(2, ((Number) afterSuccess.get("retry_count")).intValue());
        assertNotNull(afterSuccess.get("sent_at"));
        assertNull(afterSuccess.get("next_retry_at"));
    }

    @Test
    void messageMovesToFailedAfterMaxAttemptsAndStopsBeingScanned() {
        String eventId = "evt_dispatch_failed";
        String payload = "{\"eventId\":\"evt_dispatch_failed\"}";
        insertPending(eventId, payload);
        jdbc.update("UPDATE request_local_message SET retry_count = 4 WHERE event_id = ?", eventId);
        doThrow(new RuntimeException("模拟 MQ 不可用"))
            .when(messagePublisher).publish(anyString(), anyString());

        outboxApplicationService.dispatchDue();
        outboxApplicationService.dispatchDue();

        verify(messagePublisher, times(1)).publish(eventId, payload);
        Map<String, Object> row = row(eventId);
        assertEquals("FAILED", row.get("send_status"));
        assertEquals(5, ((Number) row.get("retry_count")).intValue());
        assertNull(row.get("next_retry_at"));
        assertNull(row.get("sent_at"));
    }

    @Test
    void publishSuccessWithFailedSentUpdateRedeliversSameEventId() {
        String eventId = "evt_dispatch_duplicate";
        String payload = "{\"eventId\":\"evt_dispatch_duplicate\"}";
        insertPending(eventId, payload);
        doThrow(new RuntimeException("模拟标记 SENT 失败"))
            .when(outboxPersistence).markSent(anyLong(), any(LocalDateTime.class));

        outboxApplicationService.dispatchDue();

        verify(messagePublisher, times(1)).publish(eventId, payload);
        Map<String, Object> firstAttempt = row(eventId);
        assertEquals("PENDING", firstAttempt.get("send_status"));
        assertEquals(0, ((Number) firstAttempt.get("retry_count")).intValue());

        // 恢复标记能力后下一轮会以同一个 eventId 和同一份载荷再次投递。
        doCallRealMethod().when(outboxPersistence).markSent(anyLong(), any(LocalDateTime.class));
        outboxApplicationService.dispatchDue();

        verify(messagePublisher, times(2)).publish(eventId, payload);
        assertEquals("SENT", row(eventId).get("send_status"));
    }

    private void insertPending(String eventId, String payload) {
        outboxPersistence.insert(OutboxMessage.pending(
            eventId, "PurchaseRequestApproved", payload, LocalDateTime.now(BUSINESS_ZONE)));
    }

    private void setNextRetryAt(String eventId, LocalDateTime nextRetryAt) {
        jdbc.update("UPDATE request_local_message SET next_retry_at = ? WHERE event_id = ?", nextRetryAt, eventId);
    }

    private LocalDateTime toLocalDateTime(Object value) {
        if (value instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime();
        }
        return (LocalDateTime) value;
    }

    private Map<String, Object> row(String eventId) {
        return jdbc.queryForMap(
            "SELECT send_status, retry_count, next_retry_at, sent_at FROM request_local_message WHERE event_id = ?",
            eventId);
    }
}
