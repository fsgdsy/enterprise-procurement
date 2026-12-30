package com.enterprise.procurement.purchase.infrastructure.persistence;

import com.enterprise.procurement.purchase.domain.enums.PurchaseOrderStatus;
import com.enterprise.procurement.purchase.domain.model.PurchaseOrder;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.PurchaseOrderDO;
import com.enterprise.procurement.purchase.infrastructure.persistence.mapper.PurchaseOrderMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 采购订单的数据库持久化操作。 */
@Repository
@RequiredArgsConstructor
public class PurchaseOrderPersistence {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final PurchaseOrderMapper purchaseOrderMapper;

    /** 按订单 ID 加行锁查询订单状态和订购数量，不存在时返回空。 */
    @Transactional
    public Optional<OrderState> findStateForUpdate(Long orderId) {
        PurchaseOrderDO row = purchaseOrderMapper.findByIdForUpdate(orderId);
        return row == null ? Optional.empty() : Optional.of(new OrderState(row.getId(),
            row.getOrderedQuantity(), PurchaseOrderStatus.valueOf(row.getStatus())));
    }

    /** 仅当订单仍待收货时将其置为配送中，返回是否更新成功。 */
    @Transactional
    public boolean markDelivering(Long orderId) {
        return purchaseOrderMapper.markDelivering(orderId, LocalDateTime.now(BUSINESS_ZONE)) == 1;
    }

    /** 按订单 ID 查询订单详情，不存在时返回空。 */
    @Transactional(readOnly = true)
    public Optional<OrderDetail> findDetailById(Long orderId) {
        PurchaseOrderDO row = purchaseOrderMapper.selectById(orderId);
        return row == null ? Optional.empty() : Optional.of(new OrderDetail(row.getId(), row.getOrderNo(),
            row.getPurchaseTaskItemId(), row.getSupplierId(), row.getSupplierName(), row.getOrderedQuantity(),
            PurchaseOrderStatus.valueOf(row.getStatus()), row.getDeliveryCompletedAt()));
    }

    /** 仅当订单仍在配送中时标记为交付完成，返回是否更新成功。 */
    @Transactional
    public boolean markDeliveryCompleted(Long orderId, LocalDateTime completedAt) {
        return purchaseOrderMapper.markDeliveryCompleted(orderId, completedAt, completedAt) == 1;
    }

    /** 在同一事务中插入全部订单，返回生成的订单 ID 和对应领域对象。 */
    @Transactional
    public List<SavedOrder> createAll(List<PurchaseOrder> orders) {
        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);
        List<SavedOrder> savedOrders = new ArrayList<>();
        for (PurchaseOrder order : orders) {
            PurchaseOrderDO row = new PurchaseOrderDO();
            row.setPurchaseTaskId(order.purchaseTaskId());
            row.setPurchaseTaskItemId(order.purchaseTaskItemId());
            row.setQuotationItemId(order.quotationItemId());
            row.setSupplierId(order.supplierId());
            row.setSupplierName(order.supplierName());
            row.setOrderNo(order.orderNo());
            row.setOrderedQuantity(order.orderedQuantity());
            row.setUnitPrice(order.unitPrice());
            row.setStatus(order.status().name());
            row.setDeliveryCompletedAt(null);
            row.setCreatedAt(now);
            row.setUpdatedAt(now);
            row.setVersion(0);
            purchaseOrderMapper.insert(row);
            savedOrders.add(new SavedOrder(row.getId(), order));
        }
        return List.copyOf(savedOrders);
    }

    /** 订单落库后生成的数据库标识及其来源领域对象。 */
    public record SavedOrder(Long orderId, PurchaseOrder order) {
    }

    /** 订单状态和订购数量的只读视图。 */
    public record OrderState(Long orderId, BigDecimal orderedQuantity, PurchaseOrderStatus status) {
    }

    /** 订单详情只读视图，供履约查询组装响应。 */
    public record OrderDetail(Long orderId, String orderNo, Long purchaseTaskItemId, Long supplierId,
                              String supplierName, BigDecimal orderedQuantity, PurchaseOrderStatus status,
                              LocalDateTime deliveryCompletedAt) {
    }
}
