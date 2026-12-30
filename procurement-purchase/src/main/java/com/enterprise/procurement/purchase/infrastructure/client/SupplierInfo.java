package com.enterprise.procurement.purchase.infrastructure.client;

/** 供应商查询结果，包含建单所需的名称、资质状态和合作状态。 */
public record SupplierInfo(
    Long supplierId,
    String supplierName,
    String qualificationStatus,
    String cooperationStatus) {
}
