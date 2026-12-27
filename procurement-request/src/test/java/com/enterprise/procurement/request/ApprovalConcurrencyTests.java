package com.enterprise.procurement.request;

import com.enterprise.procurement.request.application.identity.CurrentUser;
import com.enterprise.procurement.request.application.identity.UserDirectory;
import com.enterprise.procurement.request.application.service.ApprovalApplicationService;
import com.enterprise.procurement.request.application.service.ApprovalDecision;
import com.enterprise.procurement.request.application.service.PurchaseRequestApplicationService;
import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;
import com.enterprise.procurement.request.domain.model.PurchaseRequestItem;
import com.enterprise.procurement.request.infrastructure.persistence.RequestWriteConflictException;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:approvalConcurrency;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.flyway.enabled=false", "spring.cloud.nacos.discovery.enabled=false",
    "spring.cloud.discovery.enabled=false",
    "outbox.sender.enabled=false",
    "messaging.supplement-required.listener-auto-startup=false"
})
@Sql("/request-test-schema.sql")
class ApprovalConcurrencyTests {
    @Autowired ApprovalApplicationService approvalService;
    @Autowired PurchaseRequestApplicationService requestService;
    @Autowired UserDirectory userDirectory;
    @Autowired JdbcTemplate jdbc;

    private CurrentUser employee;
    private CurrentUser manager;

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
    }

    @Test
    void concurrentApproveOfSameTaskOnlyOneSucceeds() throws Exception {
        Long requestId = requestService.create("并发审批测试", items(), employee).id();
        requestService.submit(requestId, employee);
        long processId = jdbc.queryForObject(
            "SELECT id FROM approval_process_instance WHERE purchase_request_id = ?", Long.class, requestId);
        long activeTaskId = jdbc.queryForObject(
            "SELECT id FROM approval_task WHERE process_instance_id = ? AND status = 'ACTIVE'",
            Long.class, processId);

        List<Outcome<ApprovalDecision>> outcomes = runTogether(
            () -> approvalService.approve(activeTaskId, "同意", manager),
            () -> approvalService.approve(activeTaskId, "同意", manager));

        assertEquals(1, outcomes.stream().filter(outcome -> outcome.error() == null).count());
        Outcome<ApprovalDecision> failed = outcomes.stream()
            .filter(outcome -> outcome.error() != null).findFirst().orElseThrow();
        assertTrue(failed.error() instanceof RequestWriteConflictException
                || failed.error() instanceof IllegalStateException,
            "unexpected failure: " + failed.error());

        assertEquals(1, jdbc.queryForObject(
            "SELECT COUNT(*) FROM approval_record WHERE approval_task_id = ?", Integer.class, activeTaskId));
        List<String> statuses = jdbc.queryForList(
            "SELECT status FROM approval_task WHERE process_instance_id = ? ORDER BY node_order",
            String.class, processId);
        assertEquals(List.of("APPROVED", "ACTIVE", "WAITING"), statuses);
        assertEquals("IN_PROGRESS", jdbc.queryForObject(
            "SELECT status FROM approval_process_instance WHERE id = ?", String.class, processId));
        assertEquals("PENDING_APPROVAL", jdbc.queryForObject(
            "SELECT status FROM purchase_request WHERE id = ?", String.class, requestId));
        assertEquals(1, jdbc.queryForObject(
            "SELECT version FROM purchase_request WHERE id = ?", Integer.class, requestId));
    }

    @Test
    void concurrentSubmitOfSameDraftOnlyCreatesOneRound() throws Exception {
        Long requestId = requestService.create("并发提交测试", items(), employee).id();

        List<Outcome<PurchaseRequestStatus>> outcomes = runTogether(
            () -> requestService.submit(requestId, employee),
            () -> requestService.submit(requestId, employee));

        assertEquals(1, outcomes.stream().filter(outcome -> outcome.error() == null).count());
        assertEquals(PurchaseRequestStatus.PENDING_APPROVAL,
            outcomes.stream().filter(outcome -> outcome.error() == null).findFirst().orElseThrow().value());
        Outcome<PurchaseRequestStatus> failed = outcomes.stream()
            .filter(outcome -> outcome.error() != null).findFirst().orElseThrow();
        assertTrue(failed.error() instanceof RequestWriteConflictException
                || failed.error() instanceof IllegalStateException,
            "unexpected failure: " + failed.error());

        assertEquals("PENDING_APPROVAL", jdbc.queryForObject(
            "SELECT status FROM purchase_request WHERE id = ?", String.class, requestId));
        assertEquals(1, jdbc.queryForObject(
            "SELECT version FROM purchase_request WHERE id = ?", Integer.class, requestId));
        assertNotNull(jdbc.queryForObject(
            "SELECT submitted_at FROM purchase_request WHERE id = ?", java.time.LocalDateTime.class, requestId));
        assertEquals(1, jdbc.queryForObject(
            "SELECT COUNT(*) FROM approval_process_instance WHERE purchase_request_id = ?",
            Integer.class, requestId));
        assertEquals(1, jdbc.queryForObject(
            "SELECT round_no FROM approval_process_instance WHERE purchase_request_id = ?",
            Integer.class, requestId));
        List<String> statuses = jdbc.queryForList(
            "SELECT t.status FROM approval_task t JOIN approval_process_instance i ON i.id = t.process_instance_id "
                + "WHERE i.purchase_request_id = ? ORDER BY t.node_order", String.class, requestId);
        assertEquals(List.of("ACTIVE", "WAITING", "WAITING"), statuses);
    }

    private <T> List<Outcome<T>> runTogether(Callable<T> first, Callable<T> second) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Outcome<T>> firstFuture = executor.submit(() -> awaitAndRun(ready, start, first));
            Future<Outcome<T>> secondFuture = executor.submit(() -> awaitAndRun(ready, start, second));
            assertTrue(ready.await(5, TimeUnit.SECONDS), "并发线程未就绪");
            start.countDown();
            return List.of(firstFuture.get(10, TimeUnit.SECONDS),
                secondFuture.get(10, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
        }
    }

    private <T> Outcome<T> awaitAndRun(CountDownLatch ready, CountDownLatch start, Callable<T> task) {
        ready.countDown();
        try {
            start.await(5, TimeUnit.SECONDS);
            return new Outcome<>(task.call(), null);
        } catch (Throwable throwable) {
            return new Outcome<>(null, throwable);
        }
    }

    private List<PurchaseRequestItem> items() {
        return List.of(new PurchaseRequestItem("显示器", "27英寸", new BigDecimal("2"), "台"));
    }

    private record Outcome<T>(T value, Throwable error) {
    }
}
