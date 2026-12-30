package com.enterprise.procurement.purchase.infrastructure.persistence;

import com.enterprise.procurement.purchase.domain.model.AcceptanceRecord;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.AcceptanceRecordDO;
import com.enterprise.procurement.purchase.infrastructure.persistence.mapper.AcceptanceRecordMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 验收记录的数据库持久化操作。 */
@Repository
@RequiredArgsConstructor
public class AcceptanceRecordPersistence {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final AcceptanceRecordMapper acceptanceRecordMapper;

    /** 插入一条验收记录，返回生成的 ID 和对应领域对象。 */
    @Transactional
    public SavedAcceptance create(AcceptanceRecord record) {
        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);
        AcceptanceRecordDO row = new AcceptanceRecordDO();
        row.setReceiptRecordId(record.receiptRecordId());
        row.setInspectedQuantity(record.inspectedQuantity());
        row.setUnqualifiedQuantity(record.unqualifiedQuantity());
        row.setReason(record.reason());
        row.setAcceptedAt(record.acceptedAt());
        row.setAcceptedBy(record.acceptedBy());
        row.setCreatedAt(now);
        acceptanceRecordMapper.insert(row);
        return new SavedAcceptance(row.getId(), record);
    }

    /** 判断指定收货记录是否已有验收记录。 */
    @Transactional(readOnly = true)
    public boolean existsByReceiptRecordId(Long receiptRecordId) {
        return acceptanceRecordMapper.countByReceiptRecordId(receiptRecordId) > 0;
    }

    /** 汇总订单全部验收记录的验货数量。 */
    @Transactional(readOnly = true)
    public BigDecimal sumInspectedByOrderId(Long purchaseOrderId) {
        return acceptanceRecordMapper.sumInspectedByOrderId(purchaseOrderId);
    }

    /** 汇总订单全部验收记录的不合格数量。 */
    @Transactional(readOnly = true)
    public BigDecimal sumUnqualifiedByOrderId(Long purchaseOrderId) {
        return acceptanceRecordMapper.sumUnqualifiedByOrderId(purchaseOrderId);
    }

    /** 验收记录落库后生成的 ID 及对应领域对象。 */
    public record SavedAcceptance(Long acceptanceRecordId, AcceptanceRecord record) {
    }
}
