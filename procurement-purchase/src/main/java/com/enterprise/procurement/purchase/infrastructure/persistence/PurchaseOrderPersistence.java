package com.enterprise.procurement.purchase.infrastructure.persistence;

import com.enterprise.procurement.purchase.domain.model.PurchaseOrder;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.PurchaseOrderDO;
import com.enterprise.procurement.purchase.infrastructure.persistence.mapper.PurchaseOrderMapper;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 采购订单的数据库持久化操作。 */
@Repository
@RequiredArgsConstructor
public class PurchaseOrderPersistence {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final PurchaseOrderMapper purchaseOrderMapper;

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
}
