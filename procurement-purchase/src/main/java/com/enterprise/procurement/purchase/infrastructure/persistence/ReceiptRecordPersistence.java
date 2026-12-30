package com.enterprise.procurement.purchase.infrastructure.persistence;

import com.enterprise.procurement.purchase.domain.enums.ReceiptAcceptanceStatus;
import com.enterprise.procurement.purchase.domain.model.ReceiptRecord;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.ReceiptRecordDO;
import com.enterprise.procurement.purchase.infrastructure.persistence.mapper.ReceiptRecordMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 收货记录的数据库持久化操作。 */
@Repository
@RequiredArgsConstructor
public class ReceiptRecordPersistence {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final ReceiptRecordMapper receiptRecordMapper;

    /** 插入一条待验收的收货记录，返回生成的 ID 和对应领域对象。 */
    @Transactional
    public SavedReceipt create(ReceiptRecord record) {
        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);
        ReceiptRecordDO row = new ReceiptRecordDO();
        row.setPurchaseOrderId(record.purchaseOrderId());
        row.setReceivedQuantity(record.receivedQuantity());
        row.setReceivedAt(record.receivedAt());
        row.setReceivedBy(record.receivedBy());
        row.setIsLast(record.isLast());
        row.setAcceptanceStatus(record.acceptanceStatus().name());
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        receiptRecordMapper.insert(row);
        return new SavedReceipt(row.getId(), record);
    }

    /** 按 ID 查询收货记录只读视图，不存在时返回空。 */
    @Transactional(readOnly = true)
    public Optional<ReceiptView> findById(Long receiptRecordId) {
        ReceiptRecordDO row = receiptRecordMapper.selectById(receiptRecordId);
        return row == null ? Optional.empty() : Optional.of(toView(row));
    }

    /** 查询订单最后一条收货记录，不存在时返回空。 */
    @Transactional(readOnly = true)
    public Optional<ReceiptView> findLastByOrderId(Long purchaseOrderId) {
        ReceiptRecordDO row = receiptRecordMapper.findLastByOrderId(purchaseOrderId);
        return row == null ? Optional.empty() : Optional.of(toView(row));
    }

    /** 判断订单是否已有最后一条收货记录。 */
    @Transactional(readOnly = true)
    public boolean existsLast(Long purchaseOrderId) {
        return receiptRecordMapper.countLastByOrderId(purchaseOrderId) > 0;
    }

    /** 汇总订单当前累计收货数量。 */
    @Transactional(readOnly = true)
    public BigDecimal sumReceived(Long purchaseOrderId) {
        return receiptRecordMapper.sumReceivedByOrderId(purchaseOrderId);
    }

    /** 仅当收货记录仍待验收时标记为已验收，返回是否更新成功。 */
    @Transactional
    public boolean markAccepted(Long receiptRecordId) {
        return receiptRecordMapper.markAccepted(receiptRecordId, LocalDateTime.now(BUSINESS_ZONE)) == 1;
    }

    /** 按验收状态分页查询收货记录。 */
    @Transactional(readOnly = true)
    public PageData findPage(ReceiptAcceptanceStatus status, int page, int size) {
        List<ReceiptView> items = receiptRecordMapper.findPageByStatus(status.name(), size, (page - 1) * size)
            .stream()
            .map(ReceiptRecordPersistence::toView)
            .toList();
        long total = receiptRecordMapper.countByStatus(status.name());
        return new PageData(items, total, page, size);
    }

    /** 把收货记录主表行转换成只读视图。 */
    private static ReceiptView toView(ReceiptRecordDO row) {
        return new ReceiptView(row.getId(), row.getPurchaseOrderId(), row.getReceivedQuantity(),
            row.getReceivedAt(), row.getReceivedBy(), Boolean.TRUE.equals(row.getIsLast()),
            ReceiptAcceptanceStatus.valueOf(row.getAcceptanceStatus()));
    }

    /** 收货记录落库后生成的 ID 及对应领域对象。 */
    public record SavedReceipt(Long receiptId, ReceiptRecord record) {
    }

    /** 收货记录只读视图，包含响应所需全部字段。 */
    public record ReceiptView(Long receiptId, Long purchaseOrderId, BigDecimal receivedQuantity,
                              LocalDateTime receivedAt, Long receivedBy, boolean isLast,
                              ReceiptAcceptanceStatus acceptanceStatus) {
    }

    /** 收货记录分页查询结果。 */
    public record PageData(List<ReceiptView> items, long total, int page, int size) {
    }
}
