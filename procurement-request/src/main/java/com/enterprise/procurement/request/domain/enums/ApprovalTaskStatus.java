package com.enterprise.procurement.request.domain.enums;

public enum ApprovalTaskStatus {
    WAITING, ACTIVE, APPROVED, REJECTED, CANCELLED;

    public boolean terminal() {
        return this == APPROVED || this == REJECTED || this == CANCELLED;
    }
}
