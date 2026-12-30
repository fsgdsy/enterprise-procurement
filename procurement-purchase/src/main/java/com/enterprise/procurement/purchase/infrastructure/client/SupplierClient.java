package com.enterprise.procurement.purchase.infrastructure.client;

import java.util.Optional;

/** 采购模块查询供应商信息的客户端接口，后续由真实供应商服务实现替换。 */
public interface SupplierClient {

    /** 按供应商 ID 查询供应商信息，不存在或无法查询时返回空。 */
    Optional<SupplierInfo> findById(Long supplierId);
}
