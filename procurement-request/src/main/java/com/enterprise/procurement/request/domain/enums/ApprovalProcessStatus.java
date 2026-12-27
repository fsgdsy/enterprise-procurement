package com.enterprise.procurement.request.domain.enums;

public enum ApprovalProcessStatus {
    IN_PROGRESS, APPROVED, REJECTED;

    public boolean finished() {
        return this != IN_PROGRESS;
    }
}
