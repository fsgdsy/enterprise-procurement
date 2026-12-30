package com.enterprise.procurement.purchase.application.service;

import com.enterprise.procurement.common.error.BusinessException;
import com.enterprise.procurement.common.error.ErrorCode;
import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.identity.api.Role;
import com.enterprise.procurement.purchase.domain.enums.PurchaseOrderStatus;
import com.enterprise.procurement.purchase.domain.enums.ReceiptAcceptanceStatus;
import com.enterprise.procurement.purchase.domain.model.ReceiptRecord;
import com.enterprise.procurement.purchase.infrastructure.persistence.PurchaseOrderPersistence;
import com.enterprise.procurement.purchase.infrastructure.persistence.ReceiptRecordPersistence;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 收货记录用例，负责登记收货和分页查询收货记录。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReceiptRecordService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final int MAX_SIZE = 50;

    private final PurchaseOrderPersistence purchaseOrderPersistence;
    private final ReceiptRecordPersistence receiptRecordPersistence;

    /** 校验订单和数量约束后登记收货，首次收货时将订单置为配送中。 */
    @Transactional
    public ReceiptRecordPersistence.SavedReceipt create(Long purchaseOrderId, ReceiptRecord record,
                                                         CurrentUser currentUser) {
        requireReceiptRole(currentUser);
        if (record == null || !record.purchaseOrderId().equals(purchaseOrderId)) {
            throw new IllegalArgumentException("收货记录与订单不匹配");
        }
        if (record.receivedAt().isAfter(LocalDateTime.now(BUSINESS_ZONE))) {
            throw new IllegalArgumentException("收货时间不能晚于当前时间");
        }
        PurchaseOrderPersistence.OrderState order = purchaseOrderPersistence.findStateForUpdate(purchaseOrderId)
            .orElseThrow(PurchaseOrderNotFoundException::new);
        if (order.status() == PurchaseOrderStatus.DELIVERY_COMPLETED) {
            throw new BusinessException(ErrorCode.STATE_CONFLICT, "订单已交付结束，不能继续收货");
        }
        if (receiptRecordPersistence.existsLast(purchaseOrderId)) {
            throw new BusinessException(ErrorCode.STATE_CONFLICT, "订单已登记最后一次收货，不能继续收货");
        }
        BigDecimal totalReceived = receiptRecordPersistence.sumReceived(purchaseOrderId)
            .add(record.receivedQuantity());
        if (totalReceived.compareTo(order.orderedQuantity()) > 0) {
            throw new BusinessException(ErrorCode.STATE_CONFLICT, "累计收货数量不能超过订购数量");
        }
        if (order.status() == PurchaseOrderStatus.PENDING_DELIVERY
            && !purchaseOrderPersistence.markDelivering(purchaseOrderId)) {
            throw new BusinessException(ErrorCode.STATE_CONFLICT, "订单状态已变化，请刷新后重试");
        }
        ReceiptRecordPersistence.SavedReceipt saved = receiptRecordPersistence.create(record);
        log.info("收货记录登记成功 purchaseOrderId={}, receiptId={}, operatorId={}",
            purchaseOrderId, saved.receiptId(), currentUser.userId());
        return saved;
    }

    /** 按验收状态分页查询收货记录，默认查询待验收记录。 */
    @Transactional(readOnly = true)
    public ReceiptRecordPersistence.PageData query(String acceptanceStatus, int page, int size,
                                                    CurrentUser currentUser) {
        requireReceiptRole(currentUser);
        ReceiptAcceptanceStatus status = parseStatus(acceptanceStatus);
        if (page < 1) {
            throw new IllegalArgumentException("页码必须大于等于1");
        }
        if (size < 1) {
            throw new IllegalArgumentException("每页数量必须大于等于1");
        }
        return receiptRecordPersistence.findPage(status, page, Math.min(size, MAX_SIZE));
    }

    /** 校验当前用户具有收货或验收角色。 */
    private static void requireReceiptRole(CurrentUser currentUser) {
        if (!currentUser.hasRole(Role.RECEIVING_STAFF) && !currentUser.hasRole(Role.ACCEPTANCE_STAFF)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅收货或验收人员可以操作收货记录");
        }
    }

    /** 解析验收状态筛选值，空值默认待验收，非法值抛出参数异常。 */
    private static ReceiptAcceptanceStatus parseStatus(String value) {
        if (value == null || value.isBlank()) {
            return ReceiptAcceptanceStatus.PENDING_ACCEPTANCE;
        }
        try {
            return ReceiptAcceptanceStatus.valueOf(value);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("验收状态不合法：" + value);
        }
    }
}
