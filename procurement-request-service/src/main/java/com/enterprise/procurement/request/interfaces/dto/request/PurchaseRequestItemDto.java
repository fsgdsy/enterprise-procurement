package com.enterprise.procurement.request.interfaces.dto.request;

import com.enterprise.procurement.request.domain.model.PurchaseRequestItem;
import java.math.BigDecimal;

public record PurchaseRequestItemDto(String itemName, String specification, BigDecimal quantity, String unit) {
    public PurchaseRequestItem toDomain() {
        return new PurchaseRequestItem(itemName, specification, quantity, unit);
    }
}