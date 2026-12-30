package com.enterprise.procurement.purchase;

import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.identity.api.Role;
import com.enterprise.procurement.purchase.application.service.PurchaseTaskNotFoundException;
import com.enterprise.procurement.purchase.application.service.QuotationOptionsQueryResult;
import com.enterprise.procurement.purchase.application.service.QuotationOptionsQueryService;
import com.enterprise.procurement.purchase.domain.enums.PurchaseTaskStatus;
import com.enterprise.procurement.purchase.infrastructure.persistence.PurchaseTaskPersistence;
import com.enterprise.procurement.purchase.infrastructure.persistence.QuotationPersistence;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 任务报价选项查询用例测试。 */
class QuotationOptionsQueryServiceTests {
    private final PurchaseTaskPersistence taskPersistence = mock(PurchaseTaskPersistence.class);
    private final QuotationPersistence quotationPersistence = mock(QuotationPersistence.class);
    private final QuotationOptionsQueryService service =
        new QuotationOptionsQueryService(taskPersistence, quotationPersistence);
    private final CurrentUser procurementStaff = new CurrentUser(3001L, "采购员", Role.PROCUREMENT_STAFF);

    /** 查询时把报价归到对应任务项下，没有报价的任务项返回空列表。 */
    @Test
    void queryGroupsQuotationOptionsByTaskItem() {
        when(taskPersistence.findDetailById(5001L)).thenReturn(Optional.of(new PurchaseTaskPersistence.TaskDetail(
            5001L, PurchaseTaskStatus.PENDING_PROCESSING, List.of(
                new PurchaseTaskPersistence.TaskItemDetail(4501L, "笔记本电脑", "16G", new BigDecimal("10"), "台"),
                new PurchaseTaskPersistence.TaskItemDetail(4502L, "打印机", null, new BigDecimal("2"), "台")))));
        when(quotationPersistence.findOptionsByTaskId(5001L)).thenReturn(List.of(
            new QuotationPersistence.QuotationOption(6001L, 7001L, 4501L, 2001L, new BigDecimal("10"),
                new BigDecimal("4999.00"), "含税含运费")));

        QuotationOptionsQueryResult result = service.query(5001L, procurementStaff);

        assertEquals(PurchaseTaskStatus.PENDING_PROCESSING, result.status());
        assertEquals(2, result.items().size());
        assertEquals(1, result.items().get(0).quotationOptions().size());
        assertEquals(7001L, result.items().get(0).quotationOptions().get(0).quotationItemId());
        assertTrue(result.items().get(1).quotationOptions().isEmpty());
    }

    /** 采购任务不存在时抛出任务不存在异常。 */
    @Test
    void missingTaskThrowsNotFound() {
        when(taskPersistence.findDetailById(9999L)).thenReturn(Optional.empty());

        assertThrows(PurchaseTaskNotFoundException.class, () -> service.query(9999L, procurementStaff));
    }
}
