package com.enterprise.procurement.purchase;

import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.identity.api.Role;
import com.enterprise.procurement.purchase.application.service.OrderCreationRejectedException;
import com.enterprise.procurement.purchase.application.service.OrderCreationResult;
import com.enterprise.procurement.purchase.application.service.OrderCreationService;
import com.enterprise.procurement.purchase.application.service.OrderSelectionCommand;
import com.enterprise.procurement.purchase.domain.enums.PurchaseOrderStatus;
import com.enterprise.procurement.purchase.domain.enums.PurchaseTaskStatus;
import com.enterprise.procurement.purchase.domain.model.PurchaseOrder;
import com.enterprise.procurement.purchase.infrastructure.client.SupplierClient;
import com.enterprise.procurement.purchase.infrastructure.client.SupplierInfo;
import com.enterprise.procurement.purchase.infrastructure.persistence.PurchaseOrderPersistence;
import com.enterprise.procurement.purchase.infrastructure.persistence.PurchaseTaskPersistence;
import com.enterprise.procurement.purchase.infrastructure.persistence.QuotationPersistence;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 创建订单用例测试。 */
class OrderCreationServiceTests {
    private final PurchaseTaskPersistence taskPersistence = mock(PurchaseTaskPersistence.class);
    private final QuotationPersistence quotationPersistence = mock(QuotationPersistence.class);
    private final SupplierClient supplierClient = mock(SupplierClient.class);
    private final PurchaseOrderPersistence orderPersistence = mock(PurchaseOrderPersistence.class);
    private final OrderCreationService service = new OrderCreationService(
        taskPersistence, quotationPersistence, supplierClient, orderPersistence);
    private final CurrentUser procurementStaff = new CurrentUser(3001L, "采购员", Role.PROCUREMENT_STAFF);

    /** 全部任务项选择合格供应商时按任务项各创建一笔订单并把任务置为已完成。 */
    @Test
    void createsOneOrderPerTaskItemAndCompletesTask() {
        when(taskPersistence.findDetailById(5001L)).thenReturn(Optional.of(taskDetail()));
        when(quotationPersistence.findOptionsByTaskId(5001L)).thenReturn(List.of(
            option(6001L, 7001L, 4501L, 2001L, "4999.00"),
            option(6002L, 7002L, 4502L, 2001L, "100.00")));
        when(supplierClient.findById(2001L)).thenReturn(Optional.of(
            new SupplierInfo(2001L, "华东办公设备有限公司", "APPROVED", "ACTIVE")));
        when(taskPersistence.markCompleted(5001L)).thenReturn(true);
        when(orderPersistence.createAll(any())).thenAnswer(invocation -> {
            List<PurchaseOrder> orders = invocation.getArgument(0);
            List<PurchaseOrderPersistence.SavedOrder> saved = new ArrayList<>();
            long orderId = 8001L;
            for (PurchaseOrder order : orders) {
                saved.add(new PurchaseOrderPersistence.SavedOrder(orderId++, order));
            }
            return saved;
        });

        OrderCreationResult result = service.create(5001L, List.of(
            new OrderSelectionCommand(4501L, 7001L),
            new OrderSelectionCommand(4502L, 7002L)), procurementStaff);

        assertEquals(PurchaseTaskStatus.COMPLETED, result.status());
        assertEquals(2, result.orders().size());
        assertEquals(8001L, result.orders().get(0).orderId());
        assertEquals("PO5001-4501", result.orders().get(0).orderNo());
        assertEquals("华东办公设备有限公司", result.orders().get(0).supplierName());
        assertEquals(new BigDecimal("10.000"), result.orders().get(0).orderedQuantity());
        assertEquals(new BigDecimal("4999.00"), result.orders().get(0).unitPrice());
        assertEquals(PurchaseOrderStatus.PENDING_DELIVERY, result.orders().get(0).status());
        assertEquals(4502L, result.orders().get(1).purchaseTaskItemId());
        verify(supplierClient, times(1)).findById(2001L);
        verify(taskPersistence).markCompleted(5001L);
        verify(orderPersistence).createAll(any());
    }

    /** 任一任务项选择的供应商资质不合格时整体拒绝且不写任务状态和订单。 */
    @Test
    void ineligibleSupplierRejectsWholeCreation() {
        when(taskPersistence.findDetailById(5001L)).thenReturn(Optional.of(taskDetail()));
        when(quotationPersistence.findOptionsByTaskId(5001L)).thenReturn(List.of(
            option(6001L, 7001L, 4501L, 2002L, "4999.00"),
            option(6002L, 7002L, 4502L, 2002L, "100.00")));
        when(supplierClient.findById(2002L)).thenReturn(Optional.of(
            new SupplierInfo(2002L, "北方电子科技有限公司", "PENDING", "ACTIVE")));

        OrderCreationRejectedException exception = assertThrows(OrderCreationRejectedException.class,
            () -> service.create(5001L, List.of(
                new OrderSelectionCommand(4501L, 7001L),
                new OrderSelectionCommand(4502L, 7002L)), procurementStaff));

        assertEquals(2, exception.invalidSelections().size());
        assertEquals(4501L, exception.invalidSelections().get(0).purchaseTaskItemId());
        assertEquals(2002L, exception.invalidSelections().get(0).supplierId());
        assertTrue(exception.invalidSelections().get(0).reason().contains("资质状态为 PENDING"));
        verify(taskPersistence, never()).markCompleted(any());
        verify(orderPersistence, never()).createAll(any());
    }

    /** 没有覆盖全部任务项时返回参数错误且不写任务状态和订单。 */
    @Test
    void missingTaskItemSelectionIsRejected() {
        when(taskPersistence.findDetailById(5001L)).thenReturn(Optional.of(taskDetail()));

        assertThrows(IllegalArgumentException.class, () -> service.create(5001L,
            List.of(new OrderSelectionCommand(4501L, 7001L)), procurementStaff));
        verify(taskPersistence, never()).markCompleted(any());
        verify(orderPersistence, never()).createAll(any());
    }

    /** 构造包含两个任务项的待处理任务。 */
    private static PurchaseTaskPersistence.TaskDetail taskDetail() {
        return new PurchaseTaskPersistence.TaskDetail(5001L, PurchaseTaskStatus.PENDING_PROCESSING, List.of(
            new PurchaseTaskPersistence.TaskItemDetail(4501L, "笔记本电脑", "16G", new BigDecimal("10"), "台"),
            new PurchaseTaskPersistence.TaskItemDetail(4502L, "打印机", null, new BigDecimal("5"), "台")));
    }

    /** 构造指定任务项和供应商的报价候选。 */
    private static QuotationPersistence.QuotationOption option(Long quotationId, Long quotationItemId,
                                                               Long taskItemId, Long supplierId, String unitPrice) {
        return new QuotationPersistence.QuotationOption(quotationId, quotationItemId, taskItemId, supplierId,
            new BigDecimal("10"), new BigDecimal(unitPrice), "含税含运费");
    }
}
