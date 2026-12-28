package com.enterprise.procurement.request;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:approvalApi;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.flyway.enabled=false", "spring.cloud.nacos.discovery.enabled=false",
    "spring.cloud.discovery.enabled=false",
    "security.jwt.secret=test-secret-key-at-least-32-bytes-long!!",
    "outbox.sender.enabled=false",
    "messaging.supplement-required.listener-auto-startup=false"
})
@Sql("/request-test-schema.sql")
class ApprovalApiTests {
    @Autowired WebApplicationContext context;
    @Autowired JsonMapper json;
    @Autowired JdbcTemplate jdbc;
    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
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
    void fullApprovalFlowWithTodoAndDetail() throws Exception {
        MockHttpSession employee = login("zhangsan");
        MockHttpSession manager = login("lisi");
        MockHttpSession deptHead = login("wangwu");
        MockHttpSession companyHead = login("zhaoliu");
        String requestId = createRequest(employee, "研发办公设备采购");
        submit(employee, requestId);

        long numericRequestId = Long.parseLong(requestId);
        Map<String, Object> process = jdbc.queryForMap(
            "SELECT id, round_no, status, ended_at FROM approval_process_instance WHERE purchase_request_id = ?",
            numericRequestId);
        assertEquals(1, ((Number) process.get("round_no")).intValue());
        assertEquals("IN_PROGRESS", process.get("status"));
        assertNull(process.get("ended_at"));
        long processId = ((Number) process.get("id")).longValue();

        List<Map<String, Object>> tasks = jdbc.queryForList(
            "SELECT id, node_order, node_code, status, approver_id, activated_at FROM approval_task "
                + "WHERE process_instance_id = ? ORDER BY node_order", processId);
        assertEquals(3, tasks.size());
        assertEquals("ACTIVE", tasks.get(0).get("status"));
        assertEquals(2002L, ((Number) tasks.get(0).get("approver_id")).longValue());
        assertNotNull(tasks.get(0).get("activated_at"));
        assertEquals("WAITING", tasks.get(1).get("status"));
        assertEquals(2003L, ((Number) tasks.get(1).get("approver_id")).longValue());
        assertNull(tasks.get(1).get("activated_at"));
        assertEquals("WAITING", tasks.get(2).get("status"));
        assertEquals(2004L, ((Number) tasks.get(2).get("approver_id")).longValue());
        String task1 = String.valueOf(tasks.get(0).get("id"));
        String task2 = String.valueOf(tasks.get(1).get("id"));
        String task3 = String.valueOf(tasks.get(2).get("id"));

        List<Map<String, Object>> managerTodo = todo(manager);
        assertEquals(1, managerTodo.size());
        assertEquals(task1, managerTodo.get(0).get("taskId"));
        assertEquals("DEPT_MANAGER", managerTodo.get(0).get("nodeCode"));
        assertEquals(1, managerTodo.get(0).get("roundNo"));
        assertEquals(requestId, managerTodo.get(0).get("purchaseRequestId"));
        assertEquals("PENDING_APPROVAL", managerTodo.get(0).get("requestStatus"));
        assertEquals("张三", managerTodo.get(0).get("applicantName"));
        assertTrue(todo(deptHead).isEmpty());
        assertTrue(todo(employee).isEmpty());

        // 非任务审批人被拒绝；跳级处理尚未激活的任务被状态冲突拒绝。
        mockMvc.perform(authenticated(jsonPost("/api/approval-tasks/{taskId}/approve", task1), deptHead)
                .contentType(MediaType.APPLICATION_JSON).content("{\"comment\":\"越权\"}"))
            .andExpect(status().isForbidden());
        mockMvc.perform(authenticated(jsonPost("/api/approval-tasks/{taskId}/approve", task3), companyHead)
                .contentType(MediaType.APPLICATION_JSON).content("{\"comment\":\"跳级\"}"))
            .andExpect(status().isConflict());

        Map<String, Object> firstDecision = decide(manager, task1, "approve", "{\"comment\":\"同意\"}", 200);
        assertEquals(task1, firstDecision.get("taskId"));
        assertEquals(requestId, firstDecision.get("purchaseRequestId"));
        assertEquals("APPROVED", firstDecision.get("taskStatus"));
        assertEquals("PENDING_APPROVAL", firstDecision.get("requestStatus"));
        assertEquals("APPROVED", jdbc.queryForObject(
            "SELECT status FROM approval_task WHERE id = ?", String.class, Long.parseLong(task1)));
        assertEquals("ACTIVE", jdbc.queryForObject(
            "SELECT status FROM approval_task WHERE id = ?", String.class, Long.parseLong(task2)));
        assertNotNull(jdbc.queryForObject(
            "SELECT activated_at FROM approval_task WHERE id = ?", LocalDateTime.class, Long.parseLong(task2)));
        assertEquals("IN_PROGRESS", jdbc.queryForObject(
            "SELECT status FROM approval_process_instance WHERE id = ?", String.class, processId));
        assertEquals("PENDING_APPROVAL", jdbc.queryForObject(
            "SELECT status FROM purchase_request WHERE id = ?", String.class, numericRequestId));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM approval_record", Integer.class));

        // 重复审批同一任务返回冲突。
        mockMvc.perform(authenticated(jsonPost("/api/approval-tasks/{taskId}/approve", task1), manager)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isConflict());

        assertTrue(todo(manager).isEmpty());
        List<Map<String, Object>> deptHeadTodo = todo(deptHead);
        assertEquals(1, deptHeadTodo.size());
        assertEquals(task2, deptHeadTodo.get(0).get("taskId"));
        assertEquals("DEPT_HEAD", deptHeadTodo.get(0).get("nodeCode"));

        Map<String, Object> secondDecision = decide(deptHead, task2, "approve", "{}", 200);
        assertEquals("APPROVED", secondDecision.get("taskStatus"));
        assertEquals("PENDING_APPROVAL", secondDecision.get("requestStatus"));
        assertNull(jdbc.queryForObject(
            "SELECT comment FROM approval_record WHERE approval_task_id = ?", String.class, Long.parseLong(task2)));
        assertEquals("ACTIVE", jdbc.queryForObject(
            "SELECT status FROM approval_task WHERE id = ?", String.class, Long.parseLong(task3)));

        Map<String, Object> finalDecision = decide(companyHead, task3, "approve",
            "{\"comment\":\"最终同意\"}", 200);
        assertEquals("APPROVED", finalDecision.get("taskStatus"));
        assertEquals("APPROVED", finalDecision.get("requestStatus"));
        assertEquals("APPROVED", jdbc.queryForObject(
            "SELECT status FROM purchase_request WHERE id = ?", String.class, numericRequestId));
        assertEquals(2, jdbc.queryForObject(
            "SELECT version FROM purchase_request WHERE id = ?", Integer.class, numericRequestId));
        assertEquals("APPROVED", jdbc.queryForObject(
            "SELECT status FROM approval_process_instance WHERE id = ?", String.class, processId));
        assertNotNull(jdbc.queryForObject(
            "SELECT ended_at FROM approval_process_instance WHERE id = ?", LocalDateTime.class, processId));
        assertEquals(3, jdbc.queryForObject(
            "SELECT COUNT(*) FROM approval_task WHERE process_instance_id = ? AND status = 'APPROVED'",
            Integer.class, processId));
        assertEquals(3, jdbc.queryForObject("SELECT COUNT(*) FROM approval_record", Integer.class));
        assertTrue(todo(manager).isEmpty());
        assertTrue(todo(deptHead).isEmpty());
        assertTrue(todo(companyHead).isEmpty());

        Map<String, Object> detail = detail(employee, requestId, 200);
        assertEquals("APPROVED", detail.get("status"));
        assertEquals(requestId, detail.get("id"));
        assertEquals("张三", detail.get("applicantName"));
        List<Map<String, Object>> items = (List<Map<String, Object>>) detail.get("items");
        assertEquals(1, items.size());
        assertEquals("显示器", items.get(0).get("itemName"));
        List<Map<String, Object>> records = (List<Map<String, Object>>) detail.get("approvalRecords");
        assertEquals(3, records.size());
        assertEquals("DEPT_MANAGER", records.get(0).get("nodeCode"));
        assertEquals("APPROVED", records.get(0).get("result"));
        assertEquals("同意", records.get(0).get("comment"));
        assertEquals("DEPT_HEAD", records.get(1).get("nodeCode"));
        assertEquals("COMPANY_HEAD", records.get(2).get("nodeCode"));
        Map<String, Object> progress = (Map<String, Object>) detail.get("approvalProgress");
        assertEquals(1, progress.get("roundNo"));
        assertEquals("APPROVED", progress.get("status"));
        assertEquals(3, ((List<?>) progress.get("tasks")).size());
        detail(manager, requestId, 200);
    }

    @Test
    void rejectionCancelsRemainingTasksAndResubmitOpensNewRound() throws Exception {
        MockHttpSession employee = login("zhangsan");
        MockHttpSession manager = login("lisi");
        MockHttpSession deptHead = login("wangwu");
        MockHttpSession companyHead = login("zhaoliu");
        String requestId = createRequest(employee, "研发办公设备采购");
        submit(employee, requestId);
        long numericRequestId = Long.parseLong(requestId);

        List<Map<String, Object>> tasks = jdbc.queryForList(
            "SELECT id, node_order FROM approval_task ORDER BY node_order");
        String task1 = String.valueOf(tasks.get(0).get("id"));
        String task2 = String.valueOf(tasks.get(1).get("id"));
        String task3 = String.valueOf(tasks.get(2).get("id"));
        decide(manager, task1, "approve", "{\"comment\":\"同意\"}", 200);

        // 驳回意见必填。
        mockMvc.perform(authenticated(jsonPost("/api/approval-tasks/{taskId}/reject", task2), deptHead)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest());
        mockMvc.perform(authenticated(jsonPost("/api/approval-tasks/{taskId}/reject", task2), deptHead)
                .contentType(MediaType.APPLICATION_JSON).content("{\"comment\":\"   \"}"))
            .andExpect(status().isBadRequest());
        assertEquals("ACTIVE", jdbc.queryForObject(
            "SELECT status FROM approval_task WHERE id = ?", String.class, Long.parseLong(task2)));

        Map<String, Object> rejected = decide(deptHead, task2, "reject", "{\"comment\":\"请确认数量\"}", 200);
        assertEquals("REJECTED", rejected.get("taskStatus"));
        assertEquals("REJECTED", rejected.get("requestStatus"));
        assertEquals("REJECTED", jdbc.queryForObject(
            "SELECT status FROM purchase_request WHERE id = ?", String.class, numericRequestId));
        assertEquals("REJECTED", jdbc.queryForObject(
            "SELECT status FROM approval_task WHERE id = ?", String.class, Long.parseLong(task2)));
        assertEquals("CANCELLED", jdbc.queryForObject(
            "SELECT status FROM approval_task WHERE id = ?", String.class, Long.parseLong(task3)));
        assertEquals("REJECTED", jdbc.queryForObject(
            "SELECT status FROM approval_process_instance WHERE purchase_request_id = ?", String.class,
            numericRequestId));
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM approval_record", Integer.class));
        assertTrue(todo(deptHead).isEmpty());
        assertTrue(todo(companyHead).isEmpty());

        // 驳回后修改并重新提交，开启第 2 轮审批。
        mockMvc.perform(authenticated(put("/api/purchase-requests/{id}", requestId), employee)
                .contentType(MediaType.APPLICATION_JSON)
                .content(content("修改后的采购原因").getBytes(StandardCharsets.UTF_8)))
            .andExpect(status().isOk());
        submit(employee, requestId);

        List<Map<String, Object>> processes = jdbc.queryForList(
            "SELECT id, round_no, status FROM approval_process_instance WHERE purchase_request_id = ? ORDER BY round_no",
            numericRequestId);
        assertEquals(2, processes.size());
        assertEquals("REJECTED", processes.get(0).get("status"));
        assertEquals(2, ((Number) processes.get(1).get("round_no")).intValue());
        assertEquals("IN_PROGRESS", processes.get(1).get("status"));
        assertEquals("REJECTED", jdbc.queryForObject(
            "SELECT status FROM approval_task WHERE id = ?", String.class, Long.parseLong(task2)));
        assertEquals("CANCELLED", jdbc.queryForObject(
            "SELECT status FROM approval_task WHERE id = ?", String.class, Long.parseLong(task3)));
        List<Map<String, Object>> round2Tasks = jdbc.queryForList(
            "SELECT id, node_order, status FROM approval_task WHERE process_instance_id = ? ORDER BY node_order",
            ((Number) processes.get(1).get("id")).longValue());
        assertEquals(3, round2Tasks.size());
        assertEquals("ACTIVE", round2Tasks.get(0).get("status"));
        assertEquals("WAITING", round2Tasks.get(1).get("status"));
        assertEquals("WAITING", round2Tasks.get(2).get("status"));

        List<Map<String, Object>> managerTodo = todo(manager);
        assertEquals(1, managerTodo.size());
        assertEquals(2, managerTodo.get(0).get("roundNo"));
        assertEquals("DEPT_MANAGER", managerTodo.get(0).get("nodeCode"));
        Map<String, Object> detail = detail(employee, requestId, 200);
        assertEquals("PENDING_APPROVAL", detail.get("status"));
        assertEquals(2, jdbc.queryForObject(
            "SELECT COUNT(*) FROM approval_record", Integer.class));
        @SuppressWarnings("unchecked")
        Map<String, Object> progress = (Map<String, Object>) detail.get("approvalProgress");
        assertEquals(2, progress.get("roundNo"));
        assertEquals("IN_PROGRESS", progress.get("status"));
        assertEquals(3, ((List<?>) progress.get("tasks")).size());

        // 旧轮次已结束的任务不能再处理。
        mockMvc.perform(authenticated(jsonPost("/api/approval-tasks/{taskId}/reject", task2), deptHead)
                .contentType(MediaType.APPLICATION_JSON).content("{\"comment\":\"旧任务\"}"))
            .andExpect(status().isConflict());
    }

    @Test
    void detailPermissionAndNotFound() throws Exception {
        MockHttpSession employee = login("zhangsan");
        MockHttpSession manager = login("lisi");
        String requestId = createRequest(employee, "草稿申请");

        Map<String, Object> draftDetail = detail(employee, requestId, 200);
        assertEquals("DRAFT", draftDetail.get("status"));
        assertNull(draftDetail.get("approvalProgress"));
        detail(manager, requestId, 403);
        detail(employee, "999999", 404);

        submit(employee, requestId);
        Map<String, Object> submittedDetail = detail(manager, requestId, 200);
        Map<String, Object> progress = (Map<String, Object>) submittedDetail.get("approvalProgress");
        assertEquals(1, progress.get("roundNo"));
        assertEquals("DEPT_MANAGER", ((List<Map<String, Object>>) progress.get("tasks")).get(0).get("nodeCode"));

        mockMvc.perform(authenticated(jsonPost("/api/approval-tasks/{taskId}/approve", "999999"), manager)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isNotFound());
        mockMvc.perform(authenticated(post("/api/supplement-requests/{id}/confirm", "999999"), employee))
            .andExpect(status().isNotFound());
    }

    @Test
    void supplementConfirmationAndResubmitRequiresAllCompleted() throws Exception {
        MockHttpSession employee = login("zhangsan");
        MockHttpSession manager = login("lisi");
        MockHttpSession deptHead = login("wangwu");
        MockHttpSession companyHead = login("zhaoliu");
        String requestId = createRequest(employee, "研发办公设备采购");
        submit(employee, requestId);
        long numericRequestId = Long.parseLong(requestId);
        String task1 = todoTaskId(manager);
        decide(manager, task1, "approve", "{\"comment\":\"同意\"}", 200);
        String task2 = todoTaskId(deptHead);
        decide(deptHead, task2, "approve", "{\"comment\":\"同意\"}", 200);
        String task3 = todoTaskId(companyHead);
        decide(companyHead, task3, "approve", "{\"comment\":\"同意\"}", 200);

        // 补充要求入站消费属于第 7 步，这里直接准备数据验证确认与重新提交规则。
        jdbc.update("UPDATE purchase_request SET status = 'SUPPLEMENT_REQUIRED' WHERE id = ?", numericRequestId);
        LocalDateTime now = LocalDateTime.of(2026, 12, 22, 12, 0);
        insertSupplement(9101L, numericRequestId, "evt-1", "[{\"field\":\"quantity\",\"description\":\"请确认数量\"}]", now);
        insertSupplement(9102L, numericRequestId, "evt-2", "[{\"field\":\"unit\",\"description\":\"请确认单位\"}]", now);

        Map<String, Object> detail = detail(employee, requestId, 200);
        assertEquals("SUPPLEMENT_REQUIRED", detail.get("status"));
        List<Map<String, Object>> supplements = (List<Map<String, Object>>) detail.get("supplementRequests");
        assertEquals(2, supplements.size());
        assertEquals("PENDING", supplements.get(0).get("status"));
        assertTrue(supplements.get(0).get("missingItems") instanceof List);
        assertEquals("quantity", ((List<Map<String, Object>>) supplements.get(0).get("missingItems"))
            .get(0).get("field"));

        mockMvc.perform(authenticated(post("/api/purchase-requests/{id}/submit", requestId), employee))
            .andExpect(status().isConflict());
        assertEquals(1, jdbc.queryForObject(
            "SELECT COUNT(*) FROM approval_process_instance WHERE purchase_request_id = ?",
            Integer.class, numericRequestId));

        mockMvc.perform(authenticated(post("/api/supplement-requests/{id}/confirm", "9101"), manager))
            .andExpect(status().isForbidden());

        Map<String, Object> confirmed = confirm(employee, "9101", 200);
        assertEquals("9101", confirmed.get("id"));
        assertEquals("COMPLETED", confirmed.get("status"));
        assertEquals("COMPLETED", jdbc.queryForObject(
            "SELECT status FROM supplement_request WHERE id = ?", String.class, 9101L));
        assertNotNull(jdbc.queryForObject(
            "SELECT completed_at FROM supplement_request WHERE id = ?", LocalDateTime.class, 9101L));

        mockMvc.perform(authenticated(post("/api/supplement-requests/{id}/confirm", "9101"), employee))
            .andExpect(status().isConflict());
        mockMvc.perform(authenticated(post("/api/purchase-requests/{id}/submit", requestId), employee))
            .andExpect(status().isConflict());

        confirm(employee, "9102", 200);
        submit(employee, requestId);
        assertEquals("PENDING_APPROVAL", jdbc.queryForObject(
            "SELECT status FROM purchase_request WHERE id = ?", String.class, numericRequestId));
        List<Map<String, Object>> processes = jdbc.queryForList(
            "SELECT round_no, status FROM approval_process_instance WHERE purchase_request_id = ? ORDER BY round_no",
            numericRequestId);
        assertEquals(2, processes.size());
        assertEquals("APPROVED", processes.get(0).get("status"));
        assertEquals(2, ((Number) processes.get(1).get("round_no")).intValue());
        assertEquals("IN_PROGRESS", processes.get(1).get("status"));
    }

    private void insertSupplement(long id, long requestId, String eventId, String missingItems, LocalDateTime now) {
        jdbc.update("""
            INSERT INTO supplement_request
              (id, purchase_request_id, procurement_task_id, source_event_id, reason, missing_items, status,
               completed_at, created_at, updated_at)
            VALUES (?, ?, ?, ?, ?, ?, 'PENDING', NULL, ?, ?)
            """, id, requestId, 5001L, eventId, "采购信息不完整", missingItems, now, now);
    }

    private MockHttpSession login(String username) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("username", username, "password", "123456"))
                    .getBytes(StandardCharsets.UTF_8)))
            .andExpect(status().isOk())
            .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private String createRequest(MockHttpSession token, String reason) throws Exception {
        MvcResult result = mockMvc.perform(authenticated(post("/api/purchase-requests"), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(content(reason).getBytes(StandardCharsets.UTF_8)))
            .andExpect(status().isOk())
            .andReturn();
        return (String) data(result).get("id");
    }

    private String content(String reason) throws Exception {
        return json.writeValueAsString(Map.of(
            "reason", reason,
            "items", List.of(Map.of(
                "itemName", "显示器",
                "specification", "27英寸 4K",
                "quantity", new BigDecimal("5"),
                "unit", "台"))));
    }

    private void submit(MockHttpSession token, String requestId) throws Exception {
        mockMvc.perform(authenticated(post("/api/purchase-requests/{id}/submit", requestId), token))
            .andExpect(status().isOk());
    }

    private List<Map<String, Object>> todo(MockHttpSession token) throws Exception {
        MvcResult result = mockMvc.perform(authenticated(get("/api/approval-tasks"), token))
            .andExpect(status().isOk())
            .andReturn();
        return (List<Map<String, Object>>) data(result).get("items");
    }

    private String todoTaskId(MockHttpSession token) throws Exception {
        return (String) todo(token).get(0).get("taskId");
    }

    private Map<String, Object> decide(MockHttpSession token, String taskId, String action, String body,
                                       int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(
                authenticated(jsonPost("/api/approval-tasks/{taskId}/" + action, taskId), token)
                    .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().is(expectedStatus))
            .andReturn();
        return data(result);
    }

    private Map<String, Object> detail(MockHttpSession token, String requestId, int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(
                authenticated(get("/api/purchase-requests/{id}", requestId), token))
            .andExpect(status().is(expectedStatus))
            .andReturn();
        return expectedStatus == 200 ? data(result) : parse(result);
    }

    private Map<String, Object> confirm(MockHttpSession token, String supplementId, int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(
                authenticated(post("/api/supplement-requests/{id}/confirm", supplementId), token))
            .andExpect(status().is(expectedStatus))
            .andReturn();
        return data(result);
    }

    private MockHttpServletRequestBuilder jsonPost(String path, String taskId) {
        return post(path, taskId);
    }

    private MockHttpServletRequestBuilder authenticated(MockHttpServletRequestBuilder builder, MockHttpSession token) {
        return builder.session(token);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parse(MvcResult result) throws Exception {
        return json.readValue(result.getResponse().getContentAsString(StandardCharsets.UTF_8), Map.class);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> data(MvcResult result) throws Exception {
        return (Map<String, Object>) parse(result).get("data");
    }
}
