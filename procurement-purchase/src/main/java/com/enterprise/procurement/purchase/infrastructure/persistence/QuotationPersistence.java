package com.enterprise.procurement.purchase.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.enterprise.procurement.purchase.domain.model.Quotation;
import com.enterprise.procurement.purchase.domain.model.QuotationItem;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.QuotationDO;
import com.enterprise.procurement.purchase.infrastructure.persistence.dataobject.QuotationItemDO;
import com.enterprise.procurement.purchase.infrastructure.persistence.mapper.QuotationItemMapper;
import com.enterprise.procurement.purchase.infrastructure.persistence.mapper.QuotationMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** 报价单和报价明细的数据库持久化操作。 */
@Repository
@RequiredArgsConstructor
public class QuotationPersistence {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final QuotationMapper quotationMapper;
    private final QuotationItemMapper quotationItemMapper;

    /** 在同一事务中插入报价单主表和全部报价明细，返回生成的标识。 */
    @Transactional
    public SavedQuotation create(Quotation quotation) {
        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);
        QuotationDO quotationRow = new QuotationDO();
        quotationRow.setPurchaseTaskId(quotation.purchaseTaskId());
        quotationRow.setSupplierId(quotation.supplierId());
        quotationRow.setQuotedAt(quotation.quotedAt());
        quotationRow.setValidUntil(quotation.validUntil());
        quotationRow.setCreatedAt(now);
        quotationMapper.insert(quotationRow);
        List<Long> itemIds = new ArrayList<>();
        for (QuotationItem item : quotation.items()) {
            QuotationItemDO itemRow = new QuotationItemDO();
            itemRow.setQuotationId(quotationRow.getId());
            itemRow.setPurchaseTaskItemId(item.purchaseTaskItemId());
            itemRow.setQuotedQuantity(item.quotedQuantity());
            itemRow.setUnitPrice(item.unitPrice());
            itemRow.setDeliveryTerms(item.deliveryTerms());
            itemRow.setCreatedAt(now);
            quotationItemMapper.insert(itemRow);
            itemIds.add(itemRow.getId());
        }
        return new SavedQuotation(quotationRow.getId(), List.copyOf(itemIds));
    }

    /** 查询任务下全部报价明细候选，包含所属报价单的供应商信息。 */
    @Transactional(readOnly = true)
    public List<QuotationOption> findOptionsByTaskId(Long purchaseTaskId) {
        List<QuotationDO> quotations = quotationMapper.selectList(
            Wrappers.<QuotationDO>lambdaQuery()
                .eq(QuotationDO::getPurchaseTaskId, purchaseTaskId)
                .orderByAsc(QuotationDO::getId));
        if (quotations.isEmpty()) {
            return List.of();
        }
        Map<Long, QuotationDO> quotationsById = new HashMap<>();
        for (QuotationDO quotation : quotations) {
            quotationsById.put(quotation.getId(), quotation);
        }
        List<QuotationItemDO> items = quotationItemMapper.selectList(
            Wrappers.<QuotationItemDO>lambdaQuery()
                .in(QuotationItemDO::getQuotationId, quotationsById.keySet())
                .orderByAsc(QuotationItemDO::getQuotationId)
                .orderByAsc(QuotationItemDO::getId));
        List<QuotationOption> options = new ArrayList<>();
        for (QuotationItemDO item : items) {
            QuotationDO quotation = quotationsById.get(item.getQuotationId());
            options.add(new QuotationOption(quotation.getId(), item.getId(), item.getPurchaseTaskItemId(),
                quotation.getSupplierId(), item.getQuotedQuantity(), item.getUnitPrice(), item.getDeliveryTerms()));
        }
        return List.copyOf(options);
    }

    /** 报价单及明细落库后生成的数据库标识。 */
    public record SavedQuotation(Long quotationId, List<Long> quotationItemIds) {
    }

    /** 报价候选只读行，包含报价单、报价明细和供应商标识。 */
    public record QuotationOption(Long quotationId, Long quotationItemId, Long purchaseTaskItemId,
                                  Long supplierId, BigDecimal quotedQuantity, BigDecimal unitPrice,
                                  String deliveryTerms) {
    }
}
