package com.enterprise.procurement.request.api;

/** 需求模块拒绝同步补充要求时抛出的业务异常。 */
public class SupplementRequirementRejectedException extends RuntimeException {

    /** 使用拒绝原因构造异常。 */
    public SupplementRequirementRejectedException(String message) {
        super(message);
    }
}
