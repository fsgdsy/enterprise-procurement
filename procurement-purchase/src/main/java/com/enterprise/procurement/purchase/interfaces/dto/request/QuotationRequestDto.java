package com.enterprise.procurement.purchase.interfaces.dto.request;

import com.enterprise.procurement.purchase.domain.model.Quotation;
import com.enterprise.procurement.purchase.domain.model.QuotationItem;
import java.time.LocalDateTime;
import java.util.List;

/** 报价录入请求体，包含供应商、报价时间、有效期和报价明细列表。 */
public record QuotationRequestDto(
    Long supplierId,
    LocalDateTime quotedAt,
    LocalDateTime validUntil,
    List<QuotationItemRequestDto> items) {

    /** 把请求体转换成指定采购任务下的报价单领域对象。 */
    public Quotation toDomain(Long purchaseTaskId) {
        if (items == null || items.isEmpty() || items.stream().anyMatch(item -> item == null)) {
            throw new IllegalArgumentException("报价明细不能为空");
        }
        List<QuotationItem> domainItems = items.stream().map(QuotationItemRequestDto::toDomain).toList();
        return new Quotation(purchaseTaskId, supplierId, quotedAt, validUntil, domainItems);
    }
}
