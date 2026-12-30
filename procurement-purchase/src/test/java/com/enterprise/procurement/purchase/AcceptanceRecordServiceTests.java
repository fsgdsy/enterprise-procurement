package com.enterprise.procurement.purchase;

import com.enterprise.procurement.common.error.BusinessException;
import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.identity.api.Role;
import com.enterprise.procurement.purchase.application.service.AcceptanceRecordService;
import com.enterprise.procurement.purchase.domain.enums.ReceiptAcceptanceStatus;
import com.enterprise.procurement.purchase.domain.model.AcceptanceRecord;
import com.enterprise.procurement.purchase.infrastructure.persistence.AcceptanceRecordPersistence;
import com.enterprise.procurement.purchase.infrastructure.persistence.ReceiptRecordPersistence;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 验收记录提交用例测试。 */
class AcceptanceRecordServiceTests {
    private final ReceiptRecordPersistence receiptPersistence = mock(ReceiptRecordPersistence.class);
    private final AcceptanceRecordPersistence acceptancePersistence = mock(AcceptanceRecordPersistence.class);
    private final AcceptanceRecordService service = new AcceptanceRecordService(
        receiptPersistence, acceptancePersistence);
    private final CurrentUser acceptance = new CurrentUser(2011L, "验收员", Role.ACCEPTANCE_STAFF);

    /** 验货数量与收货数量一致时写入验收记录并把收货记录置为已验收。 */
    @Test
    void matchingInspectedQuantityCreatesAcceptance() {
        AcceptanceRecord record = record(new BigDecimal("8"), new BigDecimal("1"));
        when(receiptPersistence.findById(10001L)).thenReturn(Optional.of(receipt(
            new BigDecimal("8"), ReceiptAcceptanceStatus.PENDING_ACCEPTANCE)));
        when(receiptPersistence.markAccepted(10001L)).thenReturn(true);
        when(acceptancePersistence.create(any())).thenReturn(
            new AcceptanceRecordPersistence.SavedAcceptance(11001L, record));

        AcceptanceRecordPersistence.SavedAcceptance saved = service.create(10001L, record, acceptance);

        assertEquals(11001L, saved.acceptanceRecordId());
        verify(receiptPersistence).markAccepted(10001L);
        verify(acceptancePersistence).create(record);
    }

    /** 验货数量不等于对应收货记录实际收货数量时拒绝且不写库。 */
    @Test
    void inspectedQuantityMismatchIsRejected() {
        AcceptanceRecord record = record(new BigDecimal("7"), new BigDecimal("1"));
        when(receiptPersistence.findById(10001L)).thenReturn(Optional.of(receipt(
            new BigDecimal("8"), ReceiptAcceptanceStatus.PENDING_ACCEPTANCE)));

        assertThrows(IllegalArgumentException.class, () -> service.create(10001L, record, acceptance));

        verify(receiptPersistence, never()).markAccepted(any());
        verify(acceptancePersistence, never()).create(any());
    }

    /** 已验收的收货记录不允许再次提交验收。 */
    @Test
    void acceptedReceiptIsRejected() {
        AcceptanceRecord record = record(new BigDecimal("8"), new BigDecimal("1"));
        when(receiptPersistence.findById(10001L)).thenReturn(Optional.of(receipt(
            new BigDecimal("8"), ReceiptAcceptanceStatus.ACCEPTED)));

        assertThrows(BusinessException.class, () -> service.create(10001L, record, acceptance));

        verify(acceptancePersistence, never()).create(any());
    }

    /** 构造指定收货数量和验收状态的收货记录视图。 */
    private static ReceiptRecordPersistence.ReceiptView receipt(BigDecimal quantity,
                                                                 ReceiptAcceptanceStatus status) {
        return new ReceiptRecordPersistence.ReceiptView(10001L, 8001L, quantity,
            LocalDateTime.now(ZoneId.of("Asia/Shanghai")).minusMinutes(5), 2010L, false, status);
    }

    /** 构造待提交的验收记录。 */
    private static AcceptanceRecord record(BigDecimal inspected, BigDecimal unqualified) {
        return new AcceptanceRecord(10001L, inspected, unqualified, "外观破损",
            LocalDateTime.now(ZoneId.of("Asia/Shanghai")), 2011L);
    }
}
