package com.enterprise.procurement.request;

import com.enterprise.procurement.request.application.identity.CurrentUser;
import com.enterprise.procurement.request.application.identity.UserDirectory;
import com.enterprise.procurement.request.application.service.ApprovalApplicationService;
import com.enterprise.procurement.request.application.service.PurchaseRequestApplicationService;
import com.enterprise.procurement.request.domain.model.PurchaseRequestItem;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:approvalOutbox;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.flyway.enabled=false", "spring.cloud.nacos.discovery.enabled=false",
    "spring.cloud.discovery.enabled=false",
    "outbox.sender.enabled=false",
    "messaging.supplement-required.listener-auto-startup=false"
})
@Sql("/request-test-schema.sql")
class ApprovalOutboxTests {
    @Autowired PurchaseRequestApplicationService requestService;
    @Autowired ApprovalApplicationService approvalService;
    @Autowired UserDirectory userDirectory;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;

    private CurrentUser employee;
    private CurrentUser manager;
    private CurrentUser deptHead;
    private CurrentUser companyHead;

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
        employee = userDirectory.findById(2001L).orElseThrow().toCurrentUser();
        manager = userDirectory.findById(2002L).orElseThrow().toCurrentUser();
        deptHead = userDirectory.findById(2003L).orElseThrow().toCurrentUser();
        companyHead = userDirectory.findById(2004L).orElseThrow().toCurrentUser();
    }

    @Test
    void finalApprovalWritesOnePendingMessageWithApprovedPayload() {
        Long requestId = createSubmittedRequest();
        long processId = processId(requestId);
        long task1 = taskId(processId, 1);
        long task2 = taskId(processId, 2);
        long task3 = taskId(processId, 3);

        approvalService.approve(task1, "同意", manager);
        approvalService.approve(task2, "同意", deptHead);
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM request_local_message", Integer.class));

        approvalService.approve(task3, "最终同意", companyHead);

        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM request_local_message", Integer.class));
        Map<String, Object> row = jdbc.queryForMap(
            "SELECT event_id, event_type, payload, send_status, retry_count, next_retry_at, sent_at, "
                + "created_at, updated_at FROM request_local_message");
        String eventId = (String) row.get("event_id");
        assertTrue(eventId.matches("evt_[0-9a-f]{32}"));
        assertEquals("PurchaseRequestApproved", row.get("event_type"));
        assertEquals("PENDING", row.get("send_status"));
        assertEquals(0, ((Number) row.get("retry_count")).intValue());
        assertNull(row.get("next_retry_at"));
        assertNull(row.get("sent_at"));
        assertNotNull(row.get("created_at"));
        assertNotNull(row.get("updated_at"));

        Map<String, Object> payload = parsePayload((String) row.get("payload"));
        assertEquals(eventId, payload.get("eventId"));
        assertEquals("PurchaseRequestApproved", payload.get("eventType"));
        LocalDateTime occurredAt = LocalDateTime.parse((String) payload.get("occurredAt"));
        Map<String, Object> data = (Map<String, Object>) payload.get("data");
        assertEquals(requestId.longValue(), ((Number) data.get("purchaseRequestId")).longValue());
        assertEquals(1, ((Number) data.get("approvalRound")).intValue());
        LocalDateTime approvedAt = jdbc.queryForObject(
            "SELECT approved_at FROM approval_record WHERE approval_task_id = ?", LocalDateTime.class, task3);
        assertTrue(Duration.between(approvedAt, occurredAt).abs().compareTo(Duration.ofSeconds(1)) < 0);
    }

    @Test
    void intermediateApprovalAndRejectionDoNotWriteMessage() {
        Long requestId = createSubmittedRequest();
        long processId = processId(requestId);
        long task1 = taskId(processId, 1);
        long task2 = taskId(processId, 2);

        approvalService.approve(task1, "同意", manager);
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM request_local_message", Integer.class));

        approvalService.reject(task2, "请确认数量", deptHead);
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM request_local_message", Integer.class));
    }

    @Test
    void resubmissionAfterRejectionApprovesWithNextRoundInPayload() {
        Long requestId = createSubmittedRequest();
        long round1ProcessId = processId(requestId);
        approvalService.approve(taskId(round1ProcessId, 1), "同意", manager);
        approvalService.reject(taskId(round1ProcessId, 2), "请确认数量", deptHead);
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM request_local_message", Integer.class));

        requestService.submit(requestId, employee);
        long round2ProcessId = jdbc.queryForObject(
            "SELECT id FROM approval_process_instance WHERE purchase_request_id = ? AND round_no = 2",
            Long.class, requestId);
        approvalService.approve(taskId(round2ProcessId, 1), "同意", manager);
        approvalService.approve(taskId(round2ProcessId, 2), "同意", deptHead);
        approvalService.approve(taskId(round2ProcessId, 3), "同意", companyHead);

        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM request_local_message", Integer.class));
        Map<String, Object> row = jdbc.queryForMap(
            "SELECT event_id, payload FROM request_local_message");
        Map<String, Object> payload = parsePayload((String) row.get("payload"));
        assertEquals(row.get("event_id"), payload.get("eventId"));
        Map<String, Object> data = (Map<String, Object>) payload.get("data");
        assertEquals(requestId.longValue(), ((Number) data.get("purchaseRequestId")).longValue());
        assertEquals(2, ((Number) data.get("approvalRound")).intValue());
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parsePayload(String payload) {
        return json.readValue(payload, Map.class);
    }

    private Long createSubmittedRequest() {
        Long id = requestService.create("本地消息测试",
            List.of(new PurchaseRequestItem("显示器", "27英寸", new BigDecimal("2"), "台")), employee).id();
        requestService.submit(id, employee);
        return id;
    }

    private long processId(Long requestId) {
        return jdbc.queryForObject(
            "SELECT id FROM approval_process_instance WHERE purchase_request_id = ?",
            Long.class, requestId);
    }

    private long taskId(long processId, int nodeOrder) {
        return jdbc.queryForObject(
            "SELECT id FROM approval_task WHERE process_instance_id = ? AND node_order = ?",
            Long.class, processId, nodeOrder);
    }
}
