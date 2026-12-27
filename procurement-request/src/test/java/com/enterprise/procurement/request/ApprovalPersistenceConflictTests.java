package com.enterprise.procurement.request;

import com.enterprise.procurement.request.application.identity.CurrentUser;
import com.enterprise.procurement.request.application.identity.UserDirectory;
import com.enterprise.procurement.request.application.service.PurchaseRequestApplicationService;
import com.enterprise.procurement.request.domain.enums.ApprovalProcessStatus;
import com.enterprise.procurement.request.domain.enums.ApprovalTaskStatus;
import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;
import com.enterprise.procurement.request.domain.model.PurchaseRequestItem;
import com.enterprise.procurement.request.infrastructure.persistence.ApprovalPersistence;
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
import org.springframework.test.context.jdbc.Sql;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:approvalPersistenceConflict;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.flyway.enabled=false", "spring.cloud.nacos.discovery.enabled=false",
    "spring.cloud.discovery.enabled=false",
    "outbox.sender.enabled=false",
    "messaging.supplement-required.listener-auto-startup=false"
})
@Sql("/request-test-schema.sql")
class ApprovalPersistenceConflictTests {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 22, 10, 0);

    @Autowired RequestPersistence requestPersistence;
    @Autowired ApprovalPersistence approvalPersistence;
    @Autowired PurchaseRequestApplicationService requestService;
    @Autowired UserDirectory userDirectory;
    @Autowired JdbcTemplate jdbc;

    private CurrentUser employee;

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
    }

    @Test
    void completeActiveTaskRequiresActiveStatusAndAssignedApprover() {
        Long requestId = createSubmittedRequest();
        long processId = processId(requestId);
        long task1 = taskId(processId, 1);
        long task2 = taskId(processId, 2);

        assertThrows(RequestWriteConflictException.class,
            () -> approvalPersistence.completeActiveTask(task1, 2003L, ApprovalTaskStatus.APPROVED, NOW));
        assertEquals("ACTIVE", taskStatus(task1));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM approval_record", Integer.class));

        // 第一节点仍在激活状态，第二节点尚未激活，不能直接按激活任务处理。
        assertThrows(RequestWriteConflictException.class,
            () -> approvalPersistence.completeActiveTask(task2, 2003L, ApprovalTaskStatus.APPROVED, NOW));

        approvalPersistence.completeActiveTask(task1, 2002L, ApprovalTaskStatus.APPROVED, NOW);
        assertEquals("APPROVED", taskStatus(task1));
        assertThrows(RequestWriteConflictException.class,
            () -> approvalPersistence.completeActiveTask(task1, 2002L, ApprovalTaskStatus.APPROVED, NOW));
    }

    @Test
    void activateWaitingTaskOnlyWorksOnceFromWaiting() {
        Long requestId = createSubmittedRequest();
        long processId = processId(requestId);
        long task1 = taskId(processId, 1);
        long task2 = taskId(processId, 2);

        assertThrows(RequestWriteConflictException.class,
            () -> approvalPersistence.activateWaitingTask(task1, NOW));
        assertEquals("ACTIVE", taskStatus(task1));

        approvalPersistence.completeActiveTask(task1, 2002L, ApprovalTaskStatus.APPROVED, NOW);
        approvalPersistence.activateWaitingTask(task2, NOW);
        assertEquals("ACTIVE", taskStatus(task2));
        assertThrows(RequestWriteConflictException.class,
            () -> approvalPersistence.activateWaitingTask(task2, NOW));
    }

    @Test
    void finishProcessOnlyWorksOnceFromInProgress() {
        Long requestId = createSubmittedRequest();
        long processId = processId(requestId);

        approvalPersistence.finishProcess(processId, ApprovalProcessStatus.REJECTED, NOW);
        assertEquals("REJECTED", jdbc.queryForObject(
            "SELECT status FROM approval_process_instance WHERE id = ?", String.class, processId));
        assertThrows(RequestWriteConflictException.class,
            () -> approvalPersistence.finishProcess(processId, ApprovalProcessStatus.REJECTED, NOW));
    }

    @Test
    void cancelWaitingTasksOnlyCancelsWaitingRows() {
        Long requestId = createSubmittedRequest();
        long processId = processId(requestId);
        long task1 = taskId(processId, 1);
        long task2 = taskId(processId, 2);
        long task3 = taskId(processId, 3);
        approvalPersistence.completeActiveTask(task1, 2002L, ApprovalTaskStatus.APPROVED, NOW);
        approvalPersistence.activateWaitingTask(task2, NOW);

        approvalPersistence.cancelWaitingTasks(processId, NOW);

        assertEquals("APPROVED", taskStatus(task1));
        assertEquals("ACTIVE", taskStatus(task2));
        assertEquals("CANCELLED", taskStatus(task3));
        assertNotNull(jdbc.queryForObject(
            "SELECT completed_at FROM approval_task WHERE id = ?", LocalDateTime.class, task3));
        assertNull(jdbc.queryForObject(
            "SELECT completed_at FROM approval_task WHERE id = ?", LocalDateTime.class, task2));
    }

    @Test
    void changeStatusRequiresExpectedStatusAndVersion() {
        Long draftId = requestService.create("状态冲突测试", items(), employee).id();

        assertThrows(RequestWriteConflictException.class,
            () -> requestPersistence.changeStatus(draftId, PurchaseRequestStatus.PENDING_APPROVAL,
                PurchaseRequestStatus.APPROVED, 0));
        Map<String, Object> unchanged = jdbc.queryForMap(
            "SELECT status, version FROM purchase_request WHERE id = ?", draftId);
        assertEquals("DRAFT", unchanged.get("status"));
        assertEquals(0, ((Number) unchanged.get("version")).intValue());

        requestService.submit(draftId, employee);
        assertThrows(RequestWriteConflictException.class,
            () -> requestPersistence.changeStatus(draftId, PurchaseRequestStatus.PENDING_APPROVAL,
                PurchaseRequestStatus.APPROVED, 0));
        Map<String, Object> afterConflict = jdbc.queryForMap(
            "SELECT status, version FROM purchase_request WHERE id = ?", draftId);
        assertEquals("PENDING_APPROVAL", afterConflict.get("status"));
        assertEquals(1, ((Number) afterConflict.get("version")).intValue());
    }

    private Long createSubmittedRequest() {
        Long id = requestService.create("审批冲突测试", items(), employee).id();
        requestService.submit(id, employee);
        return id;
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
}
