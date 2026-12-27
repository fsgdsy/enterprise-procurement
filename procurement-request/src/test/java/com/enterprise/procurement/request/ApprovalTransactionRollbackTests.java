package com.enterprise.procurement.request;

import com.enterprise.procurement.request.application.identity.CurrentUser;
import com.enterprise.procurement.request.application.identity.UserDirectory;
import com.enterprise.procurement.request.application.service.ApprovalApplicationService;
import com.enterprise.procurement.request.application.service.PurchaseRequestApplicationService;
import com.enterprise.procurement.request.domain.model.OutboxMessage;
import com.enterprise.procurement.request.domain.model.PurchaseRequestItem;
import com.enterprise.procurement.request.infrastructure.persistence.ApprovalPersistence;
import com.enterprise.procurement.request.infrastructure.persistence.OutboxPersistence;
import com.enterprise.procurement.request.infrastructure.persistence.RequestPersistence;
import com.enterprise.procurement.request.infrastructure.persistence.RequestWriteConflictException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.jdbc.Sql;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:approvalRollback;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.flyway.enabled=false", "spring.cloud.nacos.discovery.enabled=false",
    "spring.cloud.discovery.enabled=false",
    "outbox.sender.enabled=false",
    "messaging.supplement-required.listener-auto-startup=false"
})
@Sql("/request-test-schema.sql")
class ApprovalTransactionRollbackTests {
    @Autowired PurchaseRequestApplicationService requestService;
    @Autowired ApprovalApplicationService approvalService;
    @Autowired UserDirectory userDirectory;
    @Autowired JdbcTemplate jdbc;
    @MockitoSpyBean ApprovalPersistence approvalPersistence;
    @MockitoSpyBean RequestPersistence requestPersistence;
    @MockitoSpyBean OutboxPersistence outboxPersistence;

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
    void submitRollsBackRequestUpdateWhenStartingRoundFails() {
        Long requestId = requestService.create("提交回滚", items(), employee).id();
        doThrow(new RuntimeException("模拟创建审批轮次失败"))
            .when(approvalPersistence).startRound(anyLong(), any(), any(LocalDateTime.class));

        assertThrows(RuntimeException.class, () -> requestService.submit(requestId, employee));

        Map<String, Object> header = jdbc.queryForMap(
            "SELECT status, version, submitted_at FROM purchase_request WHERE id = ?", requestId);
        assertEquals("DRAFT", header.get("status"));
        assertEquals(0, ((Number) header.get("version")).intValue());
        assertNull(header.get("submitted_at"));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM approval_process_instance", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM approval_task", Integer.class));
    }

    @Test
    void intermediateApprovalRollsBackTaskAndRecordWhenActivatingNextNodeFails() {
        Long requestId = createSubmittedRequest();
        long processId = processId(requestId);
        long task1 = taskId(processId, 1);
        long task2 = taskId(processId, 2);
        doThrow(new RuntimeException("模拟激活下一节点失败"))
            .when(approvalPersistence).activateWaitingTask(anyLong(), any(LocalDateTime.class));

        assertThrows(RuntimeException.class, () -> approvalService.approve(task1, "同意", manager));

        assertEquals("ACTIVE", taskStatus(task1));
        assertNull(jdbc.queryForObject(
            "SELECT completed_at FROM approval_task WHERE id = ?", LocalDateTime.class, task1));
        assertEquals("WAITING", taskStatus(task2));
        assertNull(jdbc.queryForObject(
            "SELECT activated_at FROM approval_task WHERE id = ?", LocalDateTime.class, task2));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM approval_record", Integer.class));
        assertEquals("IN_PROGRESS", processStatus(processId));
        assertUnchangedPendingRequest(requestId);
    }

    @Test
    void finalApprovalRollsBackAllWritesWhenUpdatingRequestStatusFails() {
        Long requestId = createSubmittedRequest();
        long processId = processId(requestId);
        long task1 = taskId(processId, 1);
        long task2 = taskId(processId, 2);
        long task3 = taskId(processId, 3);
        approvalService.approve(task1, "同意", manager);
        approvalService.approve(task2, "同意", deptHead);
        doThrow(new RequestWriteConflictException())
            .when(requestPersistence).changeStatus(anyLong(), any(), any(), anyInt());

        assertThrows(RequestWriteConflictException.class,
            () -> approvalService.approve(task3, "最终同意", companyHead));

        assertEquals("ACTIVE", taskStatus(task3));
        assertNull(jdbc.queryForObject(
            "SELECT completed_at FROM approval_task WHERE id = ?", LocalDateTime.class, task3));
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM approval_record", Integer.class));
        assertEquals("IN_PROGRESS", processStatus(processId));
        assertNull(jdbc.queryForObject(
            "SELECT ended_at FROM approval_process_instance WHERE id = ?", LocalDateTime.class, processId));
        assertUnchangedPendingRequest(requestId);
    }

    @Test
    void finalApprovalRollsBackAllWritesWhenInsertingOutboxMessageFails() {
        Long requestId = createSubmittedRequest();
        long processId = processId(requestId);
        long task1 = taskId(processId, 1);
        long task2 = taskId(processId, 2);
        long task3 = taskId(processId, 3);
        approvalService.approve(task1, "同意", manager);
        approvalService.approve(task2, "同意", deptHead);
        doThrow(new RuntimeException("模拟写入本地消息失败"))
            .when(outboxPersistence).insert(any(OutboxMessage.class));

        assertThrows(RuntimeException.class,
            () -> approvalService.approve(task3, "最终同意", companyHead));

        assertEquals("ACTIVE", taskStatus(task3));
        assertNull(jdbc.queryForObject(
            "SELECT completed_at FROM approval_task WHERE id = ?", LocalDateTime.class, task3));
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM approval_record", Integer.class));
        assertEquals("IN_PROGRESS", processStatus(processId));
        assertNull(jdbc.queryForObject(
            "SELECT ended_at FROM approval_process_instance WHERE id = ?", LocalDateTime.class, processId));
        assertUnchangedPendingRequest(requestId);
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM request_local_message", Integer.class));
    }

    @Test
    void rejectionRollsBackTaskRecordAndCancellationWhenFinishingProcessFails() {
        Long requestId = createSubmittedRequest();
        long processId = processId(requestId);
        long task1 = taskId(processId, 1);
        long task2 = taskId(processId, 2);
        long task3 = taskId(processId, 3);
        approvalService.approve(task1, "同意", manager);
        doThrow(new RuntimeException("模拟结束审批流程失败"))
            .when(approvalPersistence).finishProcess(anyLong(), any(), any(LocalDateTime.class));

        assertThrows(RuntimeException.class, () -> approvalService.reject(task2, "请确认数量", deptHead));

        assertEquals("ACTIVE", taskStatus(task2));
        assertEquals("WAITING", taskStatus(task3));
        assertNull(jdbc.queryForObject(
            "SELECT completed_at FROM approval_task WHERE id = ?", LocalDateTime.class, task3));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM approval_record", Integer.class));
        assertEquals("IN_PROGRESS", processStatus(processId));
        assertUnchangedPendingRequest(requestId);
    }

    private Long createSubmittedRequest() {
        Long id = requestService.create("事务回滚测试", items(), employee).id();
        requestService.submit(id, employee);
        return id;
    }

    private void assertUnchangedPendingRequest(Long requestId) {
        Map<String, Object> header = jdbc.queryForMap(
            "SELECT status, version FROM purchase_request WHERE id = ?", requestId);
        assertEquals("PENDING_APPROVAL", header.get("status"));
        assertEquals(1, ((Number) header.get("version")).intValue());
    }

    private List<PurchaseRequestItem> items() {
        return List.of(new PurchaseRequestItem("显示器", "27英寸", new BigDecimal("2"), "台"));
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

    private String taskStatus(long taskId) {
        return jdbc.queryForObject("SELECT status FROM approval_task WHERE id = ?", String.class, taskId);
    }

    private String processStatus(long processId) {
        return jdbc.queryForObject(
            "SELECT status FROM approval_process_instance WHERE id = ?", String.class, processId);
    }
}
