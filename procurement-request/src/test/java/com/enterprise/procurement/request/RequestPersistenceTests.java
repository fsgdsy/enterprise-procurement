package com.enterprise.procurement.request;

import com.enterprise.procurement.request.domain.model.PurchaseRequest;
import com.enterprise.procurement.request.domain.model.PurchaseRequestItem;
import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;
import com.enterprise.procurement.request.infrastructure.persistence.RequestPersistence;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.PurchaseRequestDO;
import com.enterprise.procurement.request.infrastructure.persistence.mapper.PurchaseRequestMapper;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:requestPersistence;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.flyway.enabled=false", "spring.cloud.nacos.discovery.enabled=false",
    "spring.cloud.discovery.enabled=false",
    "outbox.sender.enabled=false",
    "messaging.supplement-required.listener-auto-startup=false"
})
@Sql("/request-test-schema.sql")
class RequestPersistenceTests {
    @Autowired RequestPersistence persistence;
    @Autowired PurchaseRequestMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired tools.jackson.databind.json.JsonMapper json;

    private PurchaseRequestItem item(String name) {
        return new PurchaseRequestItem(name, null, new BigDecimal("2.5"), "台");
    }

    private PurchaseRequestDO header() {
        PurchaseRequestDO header = new PurchaseRequestDO();
        header.setApplicantId(1L);
        header.setApplicantName("测试申请人");
        header.setDepartmentId(2L);
        header.setDepartmentName("测试部门");
        return header;
    }

    @Test
    void serializesLongAsString() {
        assertEquals(String.valueOf((char) 34) + Long.MAX_VALUE + (char) 34, json.writeValueAsString(Long.MAX_VALUE));
    }

    @Test
    void createReplaceAndSubmit() {
        Long id = persistence.create(header(), PurchaseRequest.draft("采购", List.of(item("显示器"))));
        assertEquals("DRAFT", mapper.selectById(id).getStatus());
        persistence.replace(id, "更新原因", List.of(item("键盘"), item("鼠标")));
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM purchase_request_item WHERE purchase_request_id = ?", Integer.class, id));
        persistence.submit(id, List.of());
        assertEquals(PurchaseRequestStatus.PENDING_APPROVAL.name(), mapper.selectById(id).getStatus());
        assertEquals(2, mapper.selectById(id).getVersion());
        assertNotNull(mapper.selectById(id).getSubmittedAt());
        assertThrows(IllegalStateException.class, () -> persistence.submit(id, List.of()));
    }

    @Test
    void failedItemInsertRollsBackHeaderAndReplacement() {
        int before = jdbc.queryForObject("SELECT COUNT(*) FROM purchase_request", Integer.class);
        assertThrows(DataAccessException.class, () -> persistence.create(header(),
            PurchaseRequest.draft("失败创建", List.of(item("FAIL")))));
        assertEquals(before, jdbc.queryForObject("SELECT COUNT(*) FROM purchase_request", Integer.class));
        Long id = persistence.create(header(), PurchaseRequest.draft("原原因", List.of(item("显示器"))));
        assertThrows(DataAccessException.class, () -> persistence.replace(id, "新原因", List.of(item("FAIL"))));
        assertEquals("原原因", mapper.selectById(id).getReason());
        assertEquals(0, mapper.selectById(id).getVersion());
        assertEquals("显示器", jdbc.queryForObject("SELECT item_name FROM purchase_request_item WHERE purchase_request_id = ?", String.class, id));
    }

    @Test
    void staleVersionCannotUpdate() {
        Long id = persistence.create(header(), PurchaseRequest.draft("采购", List.of(item("显示器"))));
        var header = mapper.selectById(id);
        assertEquals(1, mapper.submit(id, header.getVersion(), header.getStatus(), java.time.LocalDateTime.now()));
        assertEquals(0, mapper.submit(id, header.getVersion(), header.getStatus(), java.time.LocalDateTime.now()));
    }
}