package com.enterprise.procurement.request.domain.enums;

public enum PurchaseRequestStatus {
    DRAFT, PENDING_APPROVAL, APPROVED, REJECTED, SUPPLEMENT_REQUIRED;

    public boolean editable() {
        return this == DRAFT || this == REJECTED || this == SUPPLEMENT_REQUIRED;
    }

    public boolean submittable() {
        return editable();
    }
}