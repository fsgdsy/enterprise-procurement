package com.enterprise.procurement.request.interfaces.dto.response;

import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;

public record PurchaseRequestStatusResult(Long id, PurchaseRequestStatus status) {
}
