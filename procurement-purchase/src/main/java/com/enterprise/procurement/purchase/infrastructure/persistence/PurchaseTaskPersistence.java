package com.enterprise.procurement.purchase.infrastructure.persistence;

import com.enterprise.procurement.purchase.domain.model.PurchaseTask;
import com.enterprise.procurement.purchase.domain.model.PurchaseTaskItem;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.PurchaseTaskDO;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.PurchaseTaskItemDO;
import com.enterprise.procurement.purchase.infrastructure.persistence.mapper.PurchaseTaskItemMapper;
import com.enterprise.procurement.purchase.infrastructure.persistence.mapper.PurchaseTaskMapper;
import java.time.LocalDateTime;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 采购任务的数据库持久化操作。 */
@Repository
@RequiredArgsConstructor
public class PurchaseTaskPersistence {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final PurchaseTaskMapper purchaseTaskMapper;
    private final PurchaseTaskItemMapper purchaseTaskItemMapper;

    /** 判断该申请是否已经存在采购任务。 */
    @Transactional(readOnly = true)
    public boolean existsByPurchaseRequestId(Long purchaseRequestId) {
        return purchaseTaskMapper.findByPurchaseRequestId(purchaseRequestId) != null;
    }

    /** 在同一事务中插入采购任务主表和全部任务项，返回生成的采购任务 ID。 */
    @Transactional
    public Long create(PurchaseTask task) {
        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);
        PurchaseTaskDO taskRow = new PurchaseTaskDO();
        taskRow.setPurchaseRequestId(task.purchaseRequestId());
        taskRow.setApprovalRound(task.approvalRound());
        taskRow.setStatus(task.status().name());
        taskRow.setCreatedAt(now);
        taskRow.setUpdatedAt(now);
        taskRow.setVersion(0);
        purchaseTaskMapper.insert(taskRow);
        for (PurchaseTaskItem item : task.items()) {
            PurchaseTaskItemDO itemRow = new PurchaseTaskItemDO();
            itemRow.setPurchaseTaskId(taskRow.getId());
            itemRow.setItemName(item.itemName());
            itemRow.setSpecification(item.specification());
            itemRow.setQuantity(item.quantity());
            itemRow.setUnit(item.unit());
            itemRow.setCreatedAt(now);
            purchaseTaskItemMapper.insert(itemRow);
        }
        return taskRow.getId();
    }
}
