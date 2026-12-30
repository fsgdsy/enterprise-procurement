package com.enterprise.procurement.purchase;

import com.enterprise.procurement.common.error.BusinessException;
import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.identity.api.Role;
import com.enterprise.procurement.purchase.application.service.OrderFulfillmentService;
import com.enterprise.procurement.purchase.application.service.PurchaseOutboxService;
import com.enterprise.procurement.purchase.domain.enums.PurchaseOrderStatus;
import com.enterprise.procurement.purchase.domain.enums.ReceiptAcceptanceStatus;
import com.enterprise.procurement.purchase.infrastructure.persistence.AcceptanceRecordPersistence;
import com.enterprise.procurement.purchase.infrastructure.persistence.PurchaseOrderPersistence;
import com.enterprise.procurement.purchase.infrastructure.persistence.ReceiptRecordPersistence;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 订单交付完成和履约汇总用例测试。 */
class OrderFulfillmentServiceTests {
    private final PurchaseOrderPersistence orderPersistence = mock(PurchaseOrderPersistence.class);
    private final ReceiptRecordPersistence receiptPersistence = mock(ReceiptRecordPersistence.class);
    private final AcceptanceRecordPersistence acceptancePersistence = mock(AcceptanceRecordPersistence.class);
    private final PurchaseOutboxService outboxService = mock(PurchaseOutboxService.class);
    private final OrderFulfillmentService service = new OrderFulfillmentService(
        orderPersistence, receiptPersistence, acceptancePersistence, outboxService);
    private final CurrentUser procurement = new CurrentUser(2005L, "采购员", Role.PROCUREMENT_STAFF);

    /** 最后一条收货记录已验收时完成订单并写入财务通知消息。 */
    @Test
    void lastReceiptAcceptedCompletesOrderAndWritesOutbox() {
        when(orderPersistence.findStateForUpdate(8001L)).thenReturn(Optional.of(orderState()));
        when(receiptPersistence.findLastByOrderId(8001L)).thenReturn(Optional.of(lastReceipt()));
        when(acceptancePersistence.existsByReceiptRecordId(10002L)).thenReturn(true);
        when(orderPersistence.markDeliveryCompleted(eq(8001L), any(LocalDateTime.class))).thenReturn(true);

        OrderFulfillmentService.CompletionResult result = service.complete(8001L, procurement);

        assertEquals(PurchaseOrderStatus.DELIVERY_COMPLETED, result.status());
        verify(outboxService).appendDeliveryCompleted(eq(8001L), any(LocalDateTime.class));
    }

    /** 不存在最后一条收货记录时拒绝完成订单。 */
    @Test
    void missingLastReceiptIsRejected() {
        when(orderPersistence.findStateForUpdate(8001L)).thenReturn(Optional.of(orderState()));
        when(receiptPersistence.findLastByOrderId(8001L)).thenReturn(Optional.empty());

        assertThrows(BusinessException.class, () -> service.complete(8001L, procurement));

        verify(orderPersistence, never()).markDeliveryCompleted(any(), any());
        verify(outboxService, never()).appendDeliveryCompleted(any(), any());
    }

    /** 最后一条收货记录没有验货记录时拒绝完成订单。 */
    @Test
    void unacceptedLastReceiptIsRejected() {
        when(orderPersistence.findStateForUpdate(8001L)).thenReturn(Optional.of(orderState()));
        when(receiptPersistence.findLastByOrderId(8001L)).thenReturn(Optional.of(lastReceipt()));
        when(acceptancePersistence.existsByReceiptRecordId(10002L)).thenReturn(false);

        assertThrows(BusinessException.class, () -> service.complete(8001L, procurement));

        verify(orderPersistence, never()).markDeliveryCompleted(any(), any());
        verify(outboxService, never()).appendDeliveryCompleted(any(), any());
    }

    /** 履约查询按订单收货和验收记录汇总数量。 */
    @Test
    void fulfillmentQueryCalculatesQuantities() {
        LocalDateTime completedAt = LocalDateTime.of(2026, 12, 30, 13, 30);
        when(orderPersistence.findDetailById(8001L)).thenReturn(Optional.of(
            new PurchaseOrderPersistence.OrderDetail(8001L, "PO5001-4501", 4501L, 2001L, "华东办公设备有限公司",
                new BigDecimal("10.000"), PurchaseOrderStatus.DELIVERY_COMPLETED, completedAt)));
        when(receiptPersistence.sumReceived(8001L)).thenReturn(new BigDecimal("8.000"));
        when(acceptancePersistence.sumInspectedByOrderId(8001L)).thenReturn(new BigDecimal("8.000"));
        when(acceptancePersistence.sumUnqualifiedByOrderId(8001L)).thenReturn(new BigDecimal("1.000"));

        OrderFulfillmentService.FulfillmentResult result = service.queryFulfillment(8001L);

        assertEquals(0, new BigDecimal("10.000").compareTo(result.orderedQuantity()));
        assertEquals(0, new BigDecimal("8.000").compareTo(result.receivedQuantity()));
        assertEquals(0, new BigDecimal("7.000").compareTo(result.qualifiedQuantity()));
        assertEquals(0, new BigDecimal("1.000").compareTo(result.unqualifiedQuantity()));
        assertEquals(0, new BigDecimal("2.000").compareTo(result.undeliveredQuantity()));
        assertEquals(completedAt, result.deliveryCompletedAt());
    }

    /** 构造配送中的订单状态视图。 */
    private static PurchaseOrderPersistence.OrderState orderState() {
        return new PurchaseOrderPersistence.OrderState(8001L, new BigDecimal("10.000"),
            PurchaseOrderStatus.DELIVERING);
    }

    /** 构造已验收的最后一条收货记录视图。 */
    private static ReceiptRecordPersistence.ReceiptView lastReceipt() {
        return new ReceiptRecordPersistence.ReceiptView(10002L, 8001L, new BigDecimal("2.000"),
            LocalDateTime.of(2026, 12, 30, 10, 0), 2010L, true, ReceiptAcceptanceStatus.ACCEPTED);
    }
}
