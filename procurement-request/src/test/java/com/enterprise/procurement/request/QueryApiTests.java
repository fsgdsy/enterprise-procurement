package com.enterprise.procurement.request;

import com.enterprise.procurement.request.interfaces.auth.AuthenticationFilter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:queryApi;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.flyway.enabled=false", "spring.cloud.nacos.discovery.enabled=false",
    "spring.cloud.discovery.enabled=false",
    "security.jwt.secret=test-secret-key-at-least-32-bytes-long!!",
    "outbox.sender.enabled=false",
    "messaging.supplement-required.listener-auto-startup=false"
})
@Sql("/request-test-schema.sql")
class QueryApiTests {
    @Autowired WebApplicationContext context;
    @Autowired AuthenticationFilter authenticationFilter;
    @Autowired JsonMapper json;
    @Autowired JdbcTemplate jdbc;
    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).addFilters(authenticationFilter).build();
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
    void myRequestListOnlyReturnsOwnRequestsInCreatedAtDescOrder() throws Exception {
        String employee = login("zhangsan");
        String approver = login("lisi");
        String first = createRequest(employee, "申请一");
        String second = createRequest(employee, "申请二");
        String third = createRequest(employee, "申请三");
        String other = createRequest(approver, "别人的申请");

        Map<String, Object> page = getData(get("/api/purchase-requests"), employee, 200);
        assertEquals(3L, total(page));
        assertEquals(1, ((Number) page.get("page")).intValue());
        assertEquals(10, ((Number) page.get("size")).intValue());
        List<Map<String, Object>> items = items(page);
        assertEquals(List.of(third, second, first), ids(items));
        Map<String, Object> newest = items.get(0);
        assertEquals("申请三", newest.get("reason"));
        assertEquals("DRAFT", newest.get("status"));
        assertTrue(((String) newest.get("requestNo")).startsWith("PR"));
        assertNull(newest.get("submittedAt"));
        assertNotNull(newest.get("createdAt"));

        Map<String, Object> approverPage = getData(get("/api/purchase-requests"), approver, 200);
        assertEquals(1L, total(approverPage));
        assertEquals(List.of(other), ids(items(approverPage)));

        mockMvc.perform(get("/api/purchase-requests")).andExpect(status().isUnauthorized());
    }

    @Test
    void requestListSupportsStatusFilterAndValidatesParameters() throws Exception {
        String employee = login("zhangsan");
        String first = createRequest(employee, "申请一");
        String second = createRequest(employee, "申请二");
        String third = createRequest(employee, "申请三");
        submit(employee, second);

        Map<String, Object> submitted = getData(get("/api/purchase-requests?status=PENDING_APPROVAL"),
            employee, 200);
        assertEquals(1L, total(submitted));
        assertEquals(List.of(second), ids(items(submitted)));

        Map<String, Object> drafts = getData(get("/api/purchase-requests?status=DRAFT"), employee, 200);
        assertEquals(2L, total(drafts));
        assertEquals(List.of(third, first), ids(items(drafts)));

        Map<String, Object> firstPage = getData(get("/api/purchase-requests?page=1&size=2"), employee, 200);
        assertEquals(3L, total(firstPage));
        assertEquals(2, ((Number) firstPage.get("size")).intValue());
        assertEquals(List.of(third, second), ids(items(firstPage)));
        Map<String, Object> secondPage = getData(get("/api/purchase-requests?page=2&size=2"), employee, 200);
        assertEquals(3L, total(secondPage));
        assertEquals(List.of(first), ids(items(secondPage)));

        MvcResult invalidStatus = mockMvc.perform(
                authenticated(get("/api/purchase-requests?status=UNKNOWN"), employee))
            .andExpect(status().isBadRequest())
            .andReturn();
        assertEquals("INVALID_ARGUMENT", parse(invalidStatus).get("code"));
        mockMvc.perform(authenticated(get("/api/purchase-requests?page=0"), employee))
            .andExpect(status().isBadRequest());
        mockMvc.perform(authenticated(get("/api/purchase-requests?size=0"), employee))
            .andExpect(status().isBadRequest());
        mockMvc.perform(authenticated(get("/api/purchase-requests?size=51"), employee))
            .andExpect(status().isBadRequest());
    }

    @Test
    void approvalTodoListPaginatesActiveTasksAndScopesToApprover() throws Exception {
        String employee = login("zhangsan");
        String manager = login("lisi");
        String deptHead = login("wangwu");
        String first = createRequest(employee, "申请一");
        String second = createRequest(employee, "申请二");
        submit(employee, first);
        submit(employee, second);

        Map<String, Object> firstPage = getData(get("/api/approval-tasks?page=1&size=1"), manager, 200);
        assertEquals(2L, total(firstPage));
        assertEquals(1, ((Number) firstPage.get("page")).intValue());
        assertEquals(1, ((Number) firstPage.get("size")).intValue());
        assertEquals(1, items(firstPage).size());
        Map<String, Object> secondPage = getData(get("/api/approval-tasks?page=2&size=1"), manager, 200);
        assertEquals(2L, total(secondPage));
        assertEquals(1, items(secondPage).size());

        List<String> taskIds = new ArrayList<>(taskIds(items(firstPage)));
        taskIds.addAll(taskIds(items(secondPage)));
        assertEquals(2, new HashSet<>(taskIds).size());
        List<String> activeTaskIds = jdbc.queryForList(
                "SELECT id FROM approval_task WHERE approver_id = 2002 AND status = 'ACTIVE' "
                    + "ORDER BY activated_at ASC, id ASC", Long.class)
            .stream().map(String::valueOf).toList();
        assertEquals(activeTaskIds, taskIds);

        Map<String, Object> todo = items(firstPage).get(0);
        assertEquals("部门主管", todo.get("nodeName"));
        assertEquals(1, ((Number) todo.get("roundNo")).intValue());
        assertNotNull(todo.get("activatedAt"));
        assertTrue(todo.containsKey("requestNo"));
        assertTrue(todo.containsKey("reason"));

        Map<String, Object> employeePage = getData(get("/api/approval-tasks"), employee, 200);
        assertEquals(0L, total(employeePage));
        assertTrue(items(employeePage).isEmpty());
        Map<String, Object> deptHeadPage = getData(get("/api/approval-tasks"), deptHead, 200);
        assertEquals(0L, total(deptHeadPage));
        assertTrue(items(deptHeadPage).isEmpty());

        mockMvc.perform(authenticated(get("/api/approval-tasks?page=0"), manager))
            .andExpect(status().isBadRequest());
        mockMvc.perform(authenticated(get("/api/approval-tasks?size=51"), manager))
            .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/approval-tasks")).andExpect(status().isUnauthorized());
    }

    private String login(String username) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("username", username, "password", "123456"))
                    .getBytes(StandardCharsets.UTF_8)))
            .andExpect(status().isOk())
            .andReturn();
        return (String) data(result).get("token");
    }

    private String createRequest(String token, String reason) throws Exception {
        MvcResult result = mockMvc.perform(authenticated(post("/api/purchase-requests"), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                    "reason", reason,
                    "items", List.of(Map.of(
                        "itemName", "显示器",
                        "specification", "27英寸 4K",
                        "quantity", new BigDecimal("5"),
                        "unit", "台")))).getBytes(StandardCharsets.UTF_8)))
            .andExpect(status().isOk())
            .andReturn();
        return (String) data(result).get("id");
    }

    private void submit(String token, String requestId) throws Exception {
        mockMvc.perform(authenticated(post("/api/purchase-requests/{id}/submit", requestId), token))
            .andExpect(status().isOk());
    }

    private Map<String, Object> getData(MockHttpServletRequestBuilder builder, String token, int expectedStatus)
        throws Exception {
        MvcResult result = mockMvc.perform(authenticated(builder, token))
            .andExpect(status().is(expectedStatus))
            .andReturn();
        return data(result);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> items(Map<String, Object> page) {
        return (List<Map<String, Object>>) page.get("items");
    }

    private List<String> ids(List<Map<String, Object>> items) {
        return items.stream().map(item -> (String) item.get("id")).toList();
    }

    private List<String> taskIds(List<Map<String, Object>> items) {
        return items.stream().map(item -> (String) item.get("taskId")).toList();
    }

    private long total(Map<String, Object> page) {
        return Long.parseLong(String.valueOf(page.get("total")));
    }

    private MockHttpServletRequestBuilder authenticated(MockHttpServletRequestBuilder builder, String token) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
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
