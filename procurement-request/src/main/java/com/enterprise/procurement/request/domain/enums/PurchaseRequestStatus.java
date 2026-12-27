package com.enterprise.procurement.request.domain.enums;

public enum PurchaseRequestStatus {
    DRAFT, PENDING_APPROVAL, APPROVED, REJECTED, SUPPLEMENT_REQUIRED;

    public boolean editable() {
        return this == DRAFT || this == REJECTED || this == SUPPLEMENT_REQUIRED;
    }

    public boolean submittable() {
        return editable();
    }

    /** 审批已通过或已在待补充状态时，允许采购服务继续提出补充要求。 */
    public boolean acceptsSupplement() {
        return this == APPROVED || this == SUPPLEMENT_REQUIRED;
    }

    /** 只有待补充状态的申请允许申请人确认补充要求。 */
    public boolean canConfirmSupplement() {
        return this == SUPPLEMENT_REQUIRED;
    }
}