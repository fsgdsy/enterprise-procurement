package com.enterprise.procurement.purchase.interfaces.dto.request;

import com.enterprise.procurement.purchase.domain.model.QuotationItem;
import java.math.BigDecimal;

/** 报价录入请求中的单条报价明细。 */
public record QuotationItemRequestDto(
    Long purchaseTaskItemId,
    BigDecimal quotedQuantity,
    BigDecimal unitPrice,
    String deliveryTerms) {

    /** 把请求明细转换成报价明细领域对象。 */
    public QuotationItem toDomain() {
        return new QuotationItem(purchaseTaskItemId, quotedQuantity, unitPrice, deliveryTerms);
    }
}
