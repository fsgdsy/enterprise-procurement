package com.enterprise.procurement.purchase;

import com.enterprise.procurement.common.error.BusinessException;
import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.identity.api.Role;
import com.enterprise.procurement.purchase.application.service.ReceiptRecordService;
import com.enterprise.procurement.purchase.domain.enums.PurchaseOrderStatus;
import com.enterprise.procurement.purchase.domain.enums.ReceiptAcceptanceStatus;
import com.enterprise.procurement.purchase.domain.model.ReceiptRecord;
import com.enterprise.procurement.purchase.infrastructure.persistence.PurchaseOrderPersistence;
import com.enterprise.procurement.purchase.infrastructure.persistence.ReceiptRecordPersistence;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 收货记录登记和查询用例测试。 */
class ReceiptRecordServiceTests {
    private final PurchaseOrderPersistence orderPersistence = mock(PurchaseOrderPersistence.class);
    private final ReceiptRecordPersistence receiptPersistence = mock(ReceiptRecordPersistence.class);
    private final ReceiptRecordService service = new ReceiptRecordService(orderPersistence, receiptPersistence);
    private final CurrentUser receiving = new CurrentUser(2010L, "收货员", Role.RECEIVING_STAFF);

    /** 首次收货成功后插入待验收记录并把订单置为配送中。 */
    @Test
    void firstReceiptCreatesRecordAndStartsDelivering() {
        ReceiptRecord record = record(new BigDecimal("8"), false);
        when(orderPersistence.findStateForUpdate(8001L)).thenReturn(Optional.of(new PurchaseOrderPersistence.OrderState(
            8001L, new BigDecimal("10"), PurchaseOrderStatus.PENDING_DELIVERY)));
        when(receiptPersistence.existsLast(8001L)).thenReturn(false);
        when(receiptPersistence.sumReceived(8001L)).thenReturn(BigDecimal.ZERO);
        when(orderPersistence.markDelivering(8001L)).thenReturn(true);
        when(receiptPersistence.create(any())).thenReturn(
            new ReceiptRecordPersistence.SavedReceipt(10001L, record));

        ReceiptRecordPersistence.SavedReceipt saved = service.create(8001L, record, receiving);

        assertEquals(10001L, saved.receiptId());
        verify(orderPersistence).markDelivering(8001L);
        verify(receiptPersistence).create(record);
    }

    /** 已登记最后一条收货记录后再次收货返回业务冲突且不写库。 */
    @Test
    void receiptAfterLastRecordIsRejected() {
        ReceiptRecord record = record(new BigDecimal("2"), false);
        when(orderPersistence.findStateForUpdate(8001L)).thenReturn(Optional.of(new PurchaseOrderPersistence.OrderState(
            8001L, new BigDecimal("10"), PurchaseOrderStatus.DELIVERING)));
        when(receiptPersistence.existsLast(8001L)).thenReturn(true);

        assertThrows(BusinessException.class, () -> service.create(8001L, record, receiving));

        verify(receiptPersistence, never()).create(any());
    }

    /** 累计收货超过订购数量时返回业务冲突且不写库。 */
    @Test
    void overReceivedQuantityIsRejected() {
        ReceiptRecord record = record(new BigDecimal("3"), true);
        when(orderPersistence.findStateForUpdate(8001L)).thenReturn(Optional.of(new PurchaseOrderPersistence.OrderState(
            8001L, new BigDecimal("10"), PurchaseOrderStatus.DELIVERING)));
        when(receiptPersistence.existsLast(8001L)).thenReturn(false);
        when(receiptPersistence.sumReceived(8001L)).thenReturn(new BigDecimal("8"));

        assertThrows(BusinessException.class, () -> service.create(8001L, record, receiving));

        verify(receiptPersistence, never()).create(any());
    }

    /** 查询默认筛选待验收记录，并把超过上限的每页数量截断为 50。 */
    @Test
    void queryDefaultsToPendingAndClampsPageSize() {
        ReceiptRecordPersistence.PageData expected = new ReceiptRecordPersistence.PageData(
            List.of(), 0, 1, 50);
        when(receiptPersistence.findPage(ReceiptAcceptanceStatus.PENDING_ACCEPTANCE, 1, 50))
            .thenReturn(expected);

        ReceiptRecordPersistence.PageData result = service.query(null, 1, 100, receiving);

        assertEquals(expected, result);
        ArgumentCaptor<Integer> sizeCaptor = ArgumentCaptor.forClass(Integer.class);
        verify(receiptPersistence).findPage(any(), org.mockito.ArgumentMatchers.eq(1), sizeCaptor.capture());
        assertEquals(50, sizeCaptor.getValue());
    }

    /** 构造当前时间之前的收货记录。 */
    private static ReceiptRecord record(BigDecimal quantity, boolean isLast) {
        return new ReceiptRecord(8001L, quantity,
            LocalDateTime.now(ZoneId.of("Asia/Shanghai")).minusMinutes(1), 2010L, isLast,
            ReceiptAcceptanceStatus.PENDING_ACCEPTANCE);
    }
}
