package com.enterprise.procurement.request.interfaces.dto.request;

import com.enterprise.procurement.request.domain.model.PurchaseRequestItem;
import java.util.List;

public record PurchaseRequestContentDto(String reason, List<PurchaseRequestItemDto> items) {
    public List<PurchaseRequestItem> toDomainItems() {
        if (items == null || items.isEmpty() || items.stream().anyMatch(item -> item == null)) {
            throw new IllegalArgumentException("申请明细不能为空");
        }
        return items.stream().map(PurchaseRequestItemDto::toDomain).toList();
    }
}