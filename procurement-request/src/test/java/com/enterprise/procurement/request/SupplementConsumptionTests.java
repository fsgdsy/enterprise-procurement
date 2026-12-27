package com.enterprise.procurement.request;

import com.enterprise.procurement.request.application.service.SupplementApplicationService;
import com.enterprise.procurement.request.application.service.SupplementEventConflictException;
import com.enterprise.procurement.request.application.service.SupplementEventRejectedException;
import com.enterprise.procurement.request.application.service.SupplementReceiveOutcome;
import com.enterprise.procurement.request.application.service.SupplementRequiredCommand;
import com.enterprise.procurement.request.application.service.SupplementRequiredCommand.MissingItem;
import com.enterprise.procurement.request.infrastructure.persistence.RequestPersistence;
import com.enterprise.procurement.request.infrastructure.persistence.RequestWriteConflictException;
import com.enterprise.procurement.request.interfaces.mq.PurchaseRequestSupplementConsumer;
import com.rabbitmq.client.Channel;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.jdbc.Sql;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:supplementConsumption;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.flyway.enabled=false", "spring.cloud.nacos.discovery.enabled=false",
    "spring.cloud.discovery.enabled=false",
    "outbox.sender.enabled=false",
    "messaging.supplement-required.listener-auto-startup=false"
})
@Sql("/request-test-schema.sql")
class SupplementConsumptionTests {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    @Autowired SupplementApplicationService supplementApplicationService;
    @Autowired PurchaseRequestSupplementConsumer consumer;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @MockitoSpyBean RequestPersistence requestPersistence;

    @BeforeEach
    void setUp() {
        jdbc.update("DELETE FROM request_local_message");
        jdbc.update("DELETE FROM approval_record");
        jdbc.update("DELETE FROM approval_task");
        jdbc.update("DELETE FROM approval_process_instance");
        jdbc.update("DELETE FROM supplement_request");
        jdbc.update("DELETE FROM purchase_request_item");
        jdbc.update("DELETE FROM purchase_request");
        jdbc.update("DELETE FROM purchase_request_number_counter");
    }

    @Test
    void approvedRequestReceivesSupplementAndMovesToSupplementRequired() {
        insertRequest(1001L, "APPROVED", 3);

        SupplementReceiveOutcome outcome = supplementApplicationService.receiveSupplementRequired(
            command("evt-001", 1001L, 5001L));

        assertEquals(SupplementReceiveOutcome.PROCESSED, outcome);
        Map<String, Object> supplement = jdbc.queryForMap(
            "SELECT purchase_request_id, procurement_task_id, source_event_id, reason, missing_items, "
                + "status, completed_at, created_at, updated_at FROM supplement_request");
        assertEquals(1001L, ((Number) supplement.get("purchase_request_id")).longValue());
        assertEquals(5001L, ((Number) supplement.get("procurement_task_id")).longValue());
        assertEquals("evt-001", supplement.get("source_event_id"));
        assertEquals("采购申请信息不完整", supplement.get("reason"));
        assertEquals("PENDING", supplement.get("status"));
        assertNull(supplement.get("completed_at"));
        assertNotNull(supplement.get("created_at"));
        assertNotNull(supplement.get("updated_at"));
        List<Map<String, Object>> missingItems = parseMissingItems((String) supplement.get("missing_items"));
        assertEquals(2, missingItems.size());
        assertEquals("specification", missingItems.get(0).get("field"));
        assertEquals("请补充商品规格", missingItems.get(0).get("description"));
        assertEquals("deliveryDate", missingItems.get(1).get("field"));

        Map<String, Object> request = jdbc.queryForMap(
            "SELECT status, version FROM purchase_request WHERE id = 1001");
        assertEquals("SUPPLEMENT_REQUIRED", request.get("status"));
        assertEquals(4, ((Number) request.get("version")).intValue());
    }

    @Test
    void supplementRequiredRequestAcceptsAdditionalSupplementWithoutChangingStatus() {
        insertRequest(1002L, "SUPPLEMENT_REQUIRED", 5);

        SupplementReceiveOutcome outcome = supplementApplicationService.receiveSupplementRequired(
            command("evt-002", 1002L, 5001L));

        assertEquals(SupplementReceiveOutcome.PROCESSED, outcome);
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM supplement_request", Integer.class));
        Map<String, Object> request = jdbc.queryForMap(
            "SELECT status, version FROM purchase_request WHERE id = 1002");
        assertEquals("SUPPLEMENT_REQUIRED", request.get("status"));
        assertEquals(6, ((Number) request.get("version")).intValue());
    }

    @Test
    void duplicateEventIsIdempotentAndChangedContentIsConflict() {
        insertRequest(1003L, "APPROVED", 0);
        SupplementRequiredCommand command = command("evt-dup", 1003L, 5001L);

        assertEquals(SupplementReceiveOutcome.PROCESSED,
            supplementApplicationService.receiveSupplementRequired(command));
        assertEquals(SupplementReceiveOutcome.DUPLICATE,
            supplementApplicationService.receiveSupplementRequired(command));

        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM supplement_request", Integer.class));
        assertEquals(1, jdbc.queryForObject(
            "SELECT version FROM purchase_request WHERE id = 1003", Integer.class));

        SupplementRequiredCommand conflicting = command("evt-dup", 1003L, 9999L);
        assertThrows(SupplementEventConflictException.class,
            () -> supplementApplicationService.receiveSupplementRequired(conflicting));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM supplement_request", Integer.class));
        assertEquals("SUPPLEMENT_REQUIRED", jdbc.queryForObject(
            "SELECT status FROM purchase_request WHERE id = 1003", String.class));
    }

    @Test
    void unknownRequestAndIllegalStatusesAreRejectedWithoutWrites() {
        assertThrows(SupplementEventRejectedException.class,
            () -> supplementApplicationService.receiveSupplementRequired(command("evt-missing", 9999L, 5001L)));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM supplement_request", Integer.class));

        long requestId = 2001L;
        for (String status : List.of("DRAFT", "PENDING_APPROVAL", "REJECTED")) {
            long currentId = requestId;
            insertRequest(currentId, status, 2);
            String eventId = "evt-" + status;
            assertThrows(SupplementEventRejectedException.class,
                () -> supplementApplicationService.receiveSupplementRequired(
                    command(eventId, currentId, 5001L)));
            Map<String, Object> request = jdbc.queryForMap(
                "SELECT status, version FROM purchase_request WHERE id = ?", currentId);
            assertEquals(status, request.get("status"));
            assertEquals(2, ((Number) request.get("version")).intValue());
            assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM supplement_request WHERE source_event_id = ?", Integer.class, eventId));
            requestId++;
        }
    }

    @Test
    void invalidCommandIsRejectedBeforeAnyWrite() {
        assertThrows(IllegalArgumentException.class, () -> new SupplementRequiredCommand(
            " ", 1001L, 5001L, "原因", List.of(new MissingItem("field", "说明"))));
        assertThrows(IllegalArgumentException.class, () -> new SupplementRequiredCommand(
            "evt-invalid", 1001L, 5001L, "原因", List.of()));
        assertThrows(IllegalArgumentException.class, () -> new SupplementRequiredCommand(
            "evt-invalid", 1001L, 5001L, "原因", List.of(new MissingItem(" ", "说明"))));
        assertThrows(IllegalArgumentException.class, () -> new SupplementRequiredCommand(
            "evt-invalid", 1001L, 5001L, "原因", List.of(new MissingItem("field", " "))));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM supplement_request", Integer.class));
    }

    @Test
    void rollsBackSupplementInsertWhenRequestStatusUpdateFails() {
        insertRequest(1004L, "APPROVED", 1);
        doThrow(new RequestWriteConflictException())
            .when(requestPersistence).markSupplementRequired(anyLong(), any(LocalDateTime.class));

        assertThrows(RequestWriteConflictException.class,
            () -> supplementApplicationService.receiveSupplementRequired(command("evt-rollback", 1004L, 5001L)));

        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM supplement_request", Integer.class));
        Map<String, Object> request = jdbc.queryForMap(
            "SELECT status, version FROM purchase_request WHERE id = 1004");
        assertEquals("APPROVED", request.get("status"));
        assertEquals(1, ((Number) request.get("version")).intValue());
    }

    @Test
    void concurrentDuplicateEventsProduceSingleSupplement() throws Exception {
        insertRequest(1005L, "APPROVED", 0);
        SupplementRequiredCommand command = command("evt-concurrent", 1005L, 5001L);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<SupplementReceiveOutcome>> futures = List.of(
                pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return supplementApplicationService.receiveSupplementRequired(command);
                }),
                pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return supplementApplicationService.receiveSupplementRequired(command);
                }));
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            go.countDown();
            List<SupplementReceiveOutcome> outcomes = List.of(
                futures.get(0).get(10, TimeUnit.SECONDS),
                futures.get(1).get(10, TimeUnit.SECONDS));
            assertEquals(2, new HashSet<>(outcomes).size());
            assertTrue(outcomes.contains(SupplementReceiveOutcome.PROCESSED));
            assertTrue(outcomes.contains(SupplementReceiveOutcome.DUPLICATE));
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM supplement_request", Integer.class));
        assertEquals(1, jdbc.queryForObject(
            "SELECT version FROM purchase_request WHERE id = 1005", Integer.class));
    }

    @Test
    void consumerEndToEndAcknowledgesAfterTransactionPersists() throws Exception {
        insertRequest(1006L, "APPROVED", 0);
        String payload = json.writeValueAsString(Map.of(
            "eventId", "evt-e2e",
            "eventType", PurchaseRequestSupplementConsumer.EVENT_TYPE,
            "occurredAt", "2026-12-23T14:00:00",
            "data", Map.of(
                "purchaseRequestId", 1006L,
                "procurementTaskId", 5001L,
                "reason", "采购申请信息不完整",
                "missingItems", List.of(Map.of(
                    "field", "specification",
                    "description", "请补充商品规格")))));

        Channel firstChannel = mock(Channel.class);
        consumer.onMessage(message(7L, payload), firstChannel);
        verify(firstChannel).basicAck(7L, false);
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM supplement_request", Integer.class));
        assertEquals("SUPPLEMENT_REQUIRED", jdbc.queryForObject(
            "SELECT status FROM purchase_request WHERE id = 1006", String.class));

        // 重复消息确认成功但不重复写入。
        Channel duplicateChannel = mock(Channel.class);
        consumer.onMessage(message(8L, payload), duplicateChannel);
        verify(duplicateChannel).basicAck(8L, false);
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM supplement_request", Integer.class));

        // 未知申请进入拒绝流程，不重新入队。
        String unknownPayload = json.writeValueAsString(Map.of(
            "eventId", "evt-e2e-unknown",
            "eventType", PurchaseRequestSupplementConsumer.EVENT_TYPE,
            "occurredAt", "2026-12-23T14:00:00",
            "data", Map.of(
                "purchaseRequestId", 9999L,
                "procurementTaskId", 5001L,
                "reason", "采购申请信息不完整",
                "missingItems", List.of(Map.of(
                    "field", "specification",
                    "description", "请补充商品规格")))));
        Channel rejectedChannel = mock(Channel.class);
        consumer.onMessage(message(9L, unknownPayload), rejectedChannel);
        verify(rejectedChannel).basicNack(9L, false, false);
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM supplement_request", Integer.class));
    }

    private Message message(long deliveryTag, String payload) {
        MessageProperties properties = new MessageProperties();
        properties.setDeliveryTag(deliveryTag);
        return new Message(payload.getBytes(StandardCharsets.UTF_8), properties);
    }

    private SupplementRequiredCommand command(String eventId, long requestId, long taskId) {
        return new SupplementRequiredCommand(eventId, requestId, taskId, "采购申请信息不完整",
            List.of(new MissingItem("specification", "请补充商品规格"),
                new MissingItem("deliveryDate", "请补充期望交付日期")));
    }

    private void insertRequest(long id, String status, int version) {
        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);
        jdbc.update("""
            INSERT INTO purchase_request
              (id, request_no, applicant_id, applicant_name, department_id, department_name,
               reason, status, submitted_at, created_at, updated_at, version)
            VALUES (?, ?, 2001, '张三', 3001, '研发部', '测试申请', ?, ?, ?, ?, ?)
            """, id, "PR" + id, status, now, now, now, version);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> parseMissingItems(String value) {
        return json.readValue(value, List.class);
    }
}
