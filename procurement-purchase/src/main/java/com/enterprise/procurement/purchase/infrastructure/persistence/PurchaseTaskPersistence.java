package com.enterprise.procurement.purchase.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.enterprise.procurement.purchase.domain.enums.PurchaseTaskStatus;
import com.enterprise.procurement.purchase.domain.model.PurchaseTask;
import com.enterprise.procurement.purchase.domain.model.PurchaseTaskItem;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.PurchaseTaskDO;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.PurchaseTaskItemDO;
import com.enterprise.procurement.purchase.infrastructure.persistence.mapper.PurchaseTaskItemMapper;
import com.enterprise.procurement.purchase.infrastructure.persistence.mapper.PurchaseTaskMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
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

    /** 判断指定 ID 的采购任务是否存在。 */
    @Transactional(readOnly = true)
    public boolean existsById(Long purchaseTaskId) {
        return purchaseTaskMapper.selectById(purchaseTaskId) != null;
    }

    /** 查询指定采购任务的全部任务项 ID。 */
    @Transactional(readOnly = true)
    public List<Long> findItemIds(Long purchaseTaskId) {
        return purchaseTaskItemMapper.findIdsByPurchaseTaskId(purchaseTaskId);
    }

    /** 按采购任务 ID 查询任务状态及全部任务项，任务不存在时返回空。 */
    @Transactional(readOnly = true)
    public Optional<TaskDetail> findDetailById(Long purchaseTaskId) {
        PurchaseTaskDO taskRow = purchaseTaskMapper.selectById(purchaseTaskId);
        if (taskRow == null) {
            return Optional.empty();
        }
        List<TaskItemDetail> items = purchaseTaskItemMapper.selectList(
                Wrappers.<PurchaseTaskItemDO>lambdaQuery()
                    .eq(PurchaseTaskItemDO::getPurchaseTaskId, purchaseTaskId)
                    .orderByAsc(PurchaseTaskItemDO::getId))
            .stream()
            .map(row -> new TaskItemDetail(row.getId(), row.getItemName(), row.getSpecification(),
                row.getQuantity(), row.getUnit()))
            .toList();
        return Optional.of(new TaskDetail(taskRow.getId(), PurchaseTaskStatus.valueOf(taskRow.getStatus()),
            items));
    }

    /** 仅当任务仍处于待处理状态时将其标记为已完成，返回是否更新成功。 */
    @Transactional
    public boolean markCompleted(Long purchaseTaskId) {
        return purchaseTaskMapper.markCompleted(purchaseTaskId, LocalDateTime.now(BUSINESS_ZONE)) == 1;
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

    /** 任务状态及任务项的只读视图。 */
    public record TaskDetail(Long taskId, PurchaseTaskStatus status, List<TaskItemDetail> items) {
    }

    /** 任务项只读视图，包含数据库标识和需求字段。 */
    public record TaskItemDetail(Long id, String itemName, String specification, BigDecimal quantity, String unit) {
    }
}
