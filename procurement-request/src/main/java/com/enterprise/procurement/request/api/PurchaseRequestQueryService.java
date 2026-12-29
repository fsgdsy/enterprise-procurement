package com.enterprise.procurement.request.api;

import java.util.Optional;

/** 需求模块对外提供的采购申请查询接口，供模块内部调用。 */
public interface PurchaseRequestQueryService {

    /** 按申请 ID 查询申请当前视图，申请不存在时返回空。 */
    Optional<PurchaseRequestView> findById(Long purchaseRequestId);
}
