package com.enterprise.procurement.request.api;

import java.math.BigDecimal;

/** 采购申请内部查询视图中的单条明细。 */
public record PurchaseRequestItemView(
    String itemName,
    String specification,
    BigDecimal quantity,
    String unit) {
}
