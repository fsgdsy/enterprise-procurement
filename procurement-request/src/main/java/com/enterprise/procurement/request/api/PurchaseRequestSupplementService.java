package com.enterprise.procurement.request.api;

/** 需求模块向采购模块提供的同步补充要求接口。 */
public interface PurchaseRequestSupplementService {

    /** 写入补充要求并将申请置为待补充，申请不存在或状态不允许时抛出拒绝异常。 */
    void requireSupplement(SupplementRequirementCommand command);
}
