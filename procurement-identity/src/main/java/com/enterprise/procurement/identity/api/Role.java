package com.enterprise.procurement.identity.api;

/** 系统固定的角色码，每个用户只拥有其中一个角色。 */
public enum Role {
    /** 普通员工。 */
    EMPLOYEE,
    /** 审核人员。 */
    APPROVER,
    /** 采购人员。 */
    PROCUREMENT_STAFF,
    /** 收货人员。 */
    RECEIVING_STAFF,
    /** 验收人员。 */
    ACCEPTANCE_STAFF,
    /** 财务人员。 */
    FINANCE_STAFF,
    /** 供应商管理人员。 */
    SUPPLIER_MANAGER
}
