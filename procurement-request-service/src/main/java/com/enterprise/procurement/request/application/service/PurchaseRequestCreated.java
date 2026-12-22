package com.enterprise.procurement.request.application.service;

import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;

public record PurchaseRequestCreated(Long id, String requestNo, PurchaseRequestStatus status) {
}
