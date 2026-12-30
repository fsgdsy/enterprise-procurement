package com.enterprise.procurement.purchase.application.service;

import com.enterprise.procurement.common.error.BusinessException;
import com.enterprise.procurement.common.error.ErrorCode;
import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.identity.api.Role;
import com.enterprise.procurement.purchase.domain.enums.PurchaseOrderStatus;
import com.enterprise.procurement.purchase.infrastructure.persistence.AcceptanceRecordPersistence;
import com.enterprise.procurement.purchase.infrastructure.persistence.PurchaseOrderPersistence;
import com.enterprise.procurement.purchase.infrastructure.persistence.ReceiptRecordPersistence;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 订单交付完成及履约汇总查询用例。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderFulfillmentService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final PurchaseOrderPersistence purchaseOrderPersistence;
    private final ReceiptRecordPersistence receiptRecordPersistence;
    private final AcceptanceRecordPersistence acceptanceRecordPersistence;
    private final PurchaseOutboxService purchaseOutboxService;

    /** 校验最后一条收货记录已验收后，完成订单并写入财务通知本地消息。 */
    @Transactional
    public CompletionResult complete(Long orderId, CurrentUser currentUser) {
        if (!currentUser.hasRole(Role.PROCUREMENT_STAFF)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅采购人员可以确认订单交付结束");
        }
        PurchaseOrderPersistence.OrderState order = purchaseOrderPersistence.findStateForUpdate(orderId)
            .orElseThrow(PurchaseOrderNotFoundException::new);
        if (order.status() != PurchaseOrderStatus.DELIVERING) {
            throw new BusinessException(ErrorCode.STATE_CONFLICT, "订单当前状态不允许确认交付结束，请刷新后重试");
        }
        ReceiptRecordPersistence.ReceiptView lastReceipt = receiptRecordPersistence.findLastByOrderId(orderId)
            .orElseThrow(() -> new BusinessException(ErrorCode.STATE_CONFLICT, "订单不存在最后一次收货记录"));
        if (!acceptanceRecordPersistence.existsByReceiptRecordId(lastReceipt.receiptId())) {
            throw new BusinessException(ErrorCode.STATE_CONFLICT, "最后一次收货记录尚未验收");
        }
        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);
        if (!purchaseOrderPersistence.markDeliveryCompleted(orderId, now)) {
            throw new BusinessException(ErrorCode.STATE_CONFLICT, "订单状态已变化，请刷新后重试");
        }
        purchaseOutboxService.appendDeliveryCompleted(orderId, now);
        log.info("订单交付完成 orderId={}, operatorId={}", orderId, currentUser.userId());
        return new CompletionResult(orderId, PurchaseOrderStatus.DELIVERY_COMPLETED, now);
    }

    /** 按订单实时汇总期望、实际、合格、不合格和未交付数量。 */
    @Transactional(readOnly = true)
    public FulfillmentResult queryFulfillment(Long orderId) {
        PurchaseOrderPersistence.OrderDetail order = purchaseOrderPersistence.findDetailById(orderId)
            .orElseThrow(PurchaseOrderNotFoundException::new);
        BigDecimal received = valueOrZero(receiptRecordPersistence.sumReceived(orderId));
        BigDecimal inspected = valueOrZero(acceptanceRecordPersistence.sumInspectedByOrderId(orderId));
        BigDecimal unqualified = valueOrZero(acceptanceRecordPersistence.sumUnqualifiedByOrderId(orderId));
        BigDecimal qualified = inspected.subtract(unqualified);
        BigDecimal undelivered = order.orderedQuantity().subtract(received);
        return new FulfillmentResult(order.orderId(), order.orderNo(), order.purchaseTaskItemId(),
            order.supplierId(), order.supplierName(), order.orderedQuantity(), received, qualified,
            unqualified, undelivered, order.deliveryCompletedAt());
    }

    /** 把空汇总值转换成零。 */
    private static BigDecimal valueOrZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /** 订单交付完成结果。 */
    public record CompletionResult(Long orderId, PurchaseOrderStatus status, LocalDateTime deliveryCompletedAt) {
    }

    /** 订单履约事实汇总结果。 */
    public record FulfillmentResult(Long orderId, String orderNo, Long purchaseTaskItemId, Long supplierId,
                                    String supplierName, BigDecimal orderedQuantity, BigDecimal receivedQuantity,
                                    BigDecimal qualifiedQuantity, BigDecimal unqualifiedQuantity,
                                    BigDecimal undeliveredQuantity, LocalDateTime deliveryCompletedAt) {
    }
}
