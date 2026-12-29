package com.enterprise.procurement.purchase;

import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.identity.api.Role;
import com.enterprise.procurement.purchase.application.service.QuotationCreationResult;
import com.enterprise.procurement.purchase.application.service.QuotationCreationService;
import com.enterprise.procurement.purchase.domain.model.Quotation;
import com.enterprise.procurement.purchase.domain.model.QuotationItem;
import com.enterprise.procurement.purchase.infrastructure.persistence.PurchaseTaskPersistence;
import com.enterprise.procurement.purchase.infrastructure.persistence.QuotationPersistence;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 报价录入用例测试。 */
class QuotationCreationServiceTests {
    private final PurchaseTaskPersistence taskPersistence = mock(PurchaseTaskPersistence.class);
    private final QuotationPersistence quotationPersistence = mock(QuotationPersistence.class);
    private final QuotationCreationService service =
        new QuotationCreationService(taskPersistence, quotationPersistence);
    private final CurrentUser procurementStaff = new CurrentUser(3001L, "采购员", Role.PROCUREMENT_STAFF);

    /** 任务项属于当前任务且不重复时保存报价单及明细并返回标识。 */
    @Test
    void validQuotationCreatesQuotationAndItems() {
        when(taskPersistence.existsById(5001L)).thenReturn(true);
        when(taskPersistence.findItemIds(5001L)).thenReturn(List.of(4501L));
        when(quotationPersistence.create(any())).thenReturn(
            new QuotationPersistence.SavedQuotation(6001L, List.of(7001L)));
        Quotation quotation = quotation(item(4501L));

        QuotationCreationResult result = service.create(quotation, procurementStaff);

        assertEquals(6001L, result.quotationId());
        assertEquals(7001L, result.items().get(0).quotationItemId());
        assertEquals(4501L, result.items().get(0).purchaseTaskItemId());
        ArgumentCaptor<Quotation> captor = ArgumentCaptor.forClass(Quotation.class);
        verify(quotationPersistence).create(captor.capture());
        assertEquals(2001L, captor.getValue().supplierId());
    }

    /** 同一份报价内任务项重复时拒绝保存。 */
    @Test
    void duplicateTaskItemIsRejected() {
        when(taskPersistence.existsById(5001L)).thenReturn(true);
        when(taskPersistence.findItemIds(5001L)).thenReturn(List.of(4501L));
        Quotation quotation = quotation(item(4501L), item(4501L));

        assertThrows(IllegalArgumentException.class, () -> service.create(quotation, procurementStaff));
        verify(quotationPersistence, never()).create(any());
    }

    /** 报价明细包含不属于当前任务的任务项时拒绝保存。 */
    @Test
    void taskItemNotBelongingToTaskIsRejected() {
        when(taskPersistence.existsById(5001L)).thenReturn(true);
        when(taskPersistence.findItemIds(5001L)).thenReturn(List.of(4501L));
        Quotation quotation = quotation(item(9999L));

        assertThrows(IllegalArgumentException.class, () -> service.create(quotation, procurementStaff));
        verify(quotationPersistence, never()).create(any());
    }

    /** 构造指定任务项的报价单。 */
    private static Quotation quotation(QuotationItem... items) {
        return new Quotation(5001L, 2001L, LocalDateTime.of(2026, 12, 24, 10, 0),
            LocalDateTime.of(2026, 12, 31, 23, 59, 59), List.of(items));
    }

    /** 构造指定任务项的报价明细。 */
    private static QuotationItem item(Long purchaseTaskItemId) {
        return new QuotationItem(purchaseTaskItemId, new BigDecimal("10"), new BigDecimal("4999.00"), "含税含运费");
    }
}
