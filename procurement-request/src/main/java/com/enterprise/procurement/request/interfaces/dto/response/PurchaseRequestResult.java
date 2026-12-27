package com.enterprise.procurement.request.interfaces.dto.response;

import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;

public record PurchaseRequestResult(Long id, String requestNo, PurchaseRequestStatus status) {
}