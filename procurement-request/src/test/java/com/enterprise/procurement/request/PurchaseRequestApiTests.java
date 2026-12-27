package com.enterprise.procurement.request;

import com.enterprise.procurement.request.interfaces.auth.AuthenticationFilter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:requestApi;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.flyway.enabled=false", "spring.cloud.nacos.discovery.enabled=false",
    "spring.cloud.discovery.enabled=false",
    "security.jwt.secret=test-secret-key-at-least-32-bytes-long!!",
    "outbox.sender.enabled=false",
    "messaging.supplement-required.listener-auto-startup=false"
})
@Sql("/request-test-schema.sql")
class PurchaseRequestApiTests {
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
    void createUpdateSubmitFlow() throws Exception {
        String token = login("zhangsan", "123456");
        MvcResult createResult = mockMvc.perform(authenticated(post("/api/purchase-requests"), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(content("研发办公设备采购", "显示器", "5").getBytes(StandardCharsets.UTF_8)))
            .andExpect(status().isOk())
            .andReturn();
        Map<String, Object> created = data(createResult);
        String id = (String) created.get("id");
        assertNotNull(id);
        assertEquals("DRAFT", created.get("status"));
        assertTrue(((String) created.get("requestNo")).startsWith("PR"));

        long requestId = Long.parseLong(id);
        assertEquals(2001L, jdbc.queryForObject(
            "SELECT applicant_id FROM purchase_request WHERE id = ?", Long.class, requestId));
        assertEquals("张三", jdbc.queryForObject(
            "SELECT applicant_name FROM purchase_request WHERE id = ?", String.class, requestId));
        assertEquals(3001L, jdbc.queryForObject(
            "SELECT department_id FROM purchase_request WHERE id = ?", Long.class, requestId));
        assertEquals("研发部", jdbc.queryForObject(
            "SELECT department_name FROM purchase_request WHERE id = ?", String.class, requestId));

        mockMvc.perform(authenticated(put("/api/purchase-requests/{id}", id), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(content("变更后的原因", "键盘", "2").getBytes(StandardCharsets.UTF_8)))
            .andExpect(status().isOk());
        assertEquals("变更后的原因", jdbc.queryForObject(
            "SELECT reason FROM purchase_request WHERE id = ?", String.class, requestId));
        assertEquals(1, jdbc.queryForObject(
            "SELECT version FROM purchase_request WHERE id = ?", Integer.class, requestId));
        assertEquals("键盘", jdbc.queryForObject(
            "SELECT item_name FROM purchase_request_item WHERE purchase_request_id = ?", String.class, requestId));
        assertEquals(1, jdbc.queryForObject(
            "SELECT COUNT(*) FROM purchase_request_item WHERE purchase_request_id = ?", Integer.class, requestId));

        MvcResult submitResult = mockMvc.perform(authenticated(post("/api/purchase-requests/{id}/submit", id), token))
            .andExpect(status().isOk())
            .andReturn();
        Map<String, Object> submitted = data(submitResult);
        assertEquals(id, submitted.get("id"));
        assertEquals("PENDING_APPROVAL", submitted.get("status"));
        assertEquals("PENDING_APPROVAL", jdbc.queryForObject(
            "SELECT status FROM purchase_request WHERE id = ?", String.class, requestId));
        assertNotNull(jdbc.queryForObject(
            "SELECT submitted_at FROM purchase_request WHERE id = ?", LocalDateTime.class, requestId));
        assertEquals(2, jdbc.queryForObject(
            "SELECT version FROM purchase_request WHERE id = ?", Integer.class, requestId));
    }

    @Test
    void nonApplicantCannotReplaceOrSubmit() throws Exception {
        String ownerToken = login("zhangsan", "123456");
        String id = createRequest(ownerToken, "原原因", "显示器", "5");
        String otherToken = login("lisi", "123456");

        MvcResult replaceResult = mockMvc.perform(authenticated(put("/api/purchase-requests/{id}", id), otherToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(content("越权修改", "键盘", "1").getBytes(StandardCharsets.UTF_8)))
            .andExpect(status().isForbidden())
            .andReturn();
        assertEquals("FORBIDDEN", parse(replaceResult).get("code"));
        assertEquals(403, replaceResult.getResponse().getStatus());

        mockMvc.perform(authenticated(post("/api/purchase-requests/{id}/submit", id), otherToken))
            .andExpect(status().isForbidden());

        long requestId = Long.parseLong(id);
        assertEquals("DRAFT", jdbc.queryForObject(
            "SELECT status FROM purchase_request WHERE id = ?", String.class, requestId));
        assertEquals("原原因", jdbc.queryForObject(
            "SELECT reason FROM purchase_request WHERE id = ?", String.class, requestId));
    }

    @Test
    void missingRequestReturnsNotFound() throws Exception {
        String token = login("zhangsan", "123456");
        MvcResult replaceResult = mockMvc.perform(authenticated(put("/api/purchase-requests/{id}", "999999"), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(content("修改", "键盘", "1").getBytes(StandardCharsets.UTF_8)))
            .andExpect(status().isNotFound())
            .andReturn();
        assertEquals("REQUEST_NOT_FOUND", parse(replaceResult).get("code"));

        MvcResult submitResult = mockMvc.perform(
                authenticated(post("/api/purchase-requests/{id}/submit", "999999"), token))
            .andExpect(status().isNotFound())
            .andReturn();
        assertEquals("REQUEST_NOT_FOUND", parse(submitResult).get("code"));
    }

    @Test
    void stateNotAllowedReturnsConflict() throws Exception {
        String token = login("zhangsan", "123456");
        String id = createRequest(token, "原因", "显示器", "5");
        mockMvc.perform(authenticated(post("/api/purchase-requests/{id}/submit", id), token))
            .andExpect(status().isOk());

        MvcResult replaceResult = mockMvc.perform(authenticated(put("/api/purchase-requests/{id}", id), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(content("待审批期间修改", "键盘", "1").getBytes(StandardCharsets.UTF_8)))
            .andExpect(status().isConflict())
            .andReturn();
        assertEquals("STATE_CONFLICT", parse(replaceResult).get("code"));

        MvcResult submitAgain = mockMvc.perform(authenticated(post("/api/purchase-requests/{id}/submit", id), token))
            .andExpect(status().isConflict())
            .andReturn();
        assertEquals("STATE_CONFLICT", parse(submitAgain).get("code"));
    }

    @Test
    void failedWriteRollsBackTransaction() throws Exception {
        String token = login("zhangsan", "123456");
        mockMvc.perform(authenticated(post("/api/purchase-requests"), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(content("失败创建", "FAIL", "1").getBytes(StandardCharsets.UTF_8)))
            .andExpect(status().isInternalServerError());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM purchase_request", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM purchase_request_item", Integer.class));

        String id = createRequest(token, "原原因", "显示器", "5");
        mockMvc.perform(authenticated(put("/api/purchase-requests/{id}", id), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(content("失败更新", "FAIL", "1").getBytes(StandardCharsets.UTF_8)))
            .andExpect(status().isInternalServerError());

        long requestId = Long.parseLong(id);
        assertEquals("原原因", jdbc.queryForObject(
            "SELECT reason FROM purchase_request WHERE id = ?", String.class, requestId));
        assertEquals(0, jdbc.queryForObject(
            "SELECT version FROM purchase_request WHERE id = ?", Integer.class, requestId));
        assertEquals("显示器", jdbc.queryForObject(
            "SELECT item_name FROM purchase_request_item WHERE purchase_request_id = ?", String.class, requestId));
        assertEquals(1, jdbc.queryForObject(
            "SELECT COUNT(*) FROM purchase_request_item WHERE purchase_request_id = ?", Integer.class, requestId));
    }

    @Test
    void missingCredentialReturnsUnauthorized() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/purchase-requests")
                .contentType(MediaType.APPLICATION_JSON)
                .content(content("原因", "显示器", "1").getBytes(StandardCharsets.UTF_8)))
            .andExpect(status().isUnauthorized())
            .andReturn();
        assertEquals("UNAUTHENTICATED", parse(result).get("code"));
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("username", username, "password", password))
                    .getBytes(StandardCharsets.UTF_8)))
            .andExpect(status().isOk())
            .andReturn();
        return (String) data(result).get("token");
    }

    private String createRequest(String token, String reason, String itemName, String quantity) throws Exception {
        MvcResult result = mockMvc.perform(authenticated(post("/api/purchase-requests"), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(content(reason, itemName, quantity).getBytes(StandardCharsets.UTF_8)))
            .andExpect(status().isOk())
            .andReturn();
        return (String) data(result).get("id");
    }

    private MockHttpServletRequestBuilder authenticated(MockHttpServletRequestBuilder builder, String token) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private String content(String reason, String itemName, String quantity) throws Exception {
        return json.writeValueAsString(Map.of(
            "reason", reason,
            "items", java.util.List.of(Map.of(
                "itemName", itemName,
                "specification", "规格",
                "quantity", new java.math.BigDecimal(quantity),
                "unit", "台"))));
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
