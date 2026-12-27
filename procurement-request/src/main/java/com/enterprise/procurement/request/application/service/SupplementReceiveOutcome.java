package com.enterprise.procurement.request.application.service;

/** 补充要求事件消费结果：首次处理或重复事件。 */
public enum SupplementReceiveOutcome {
    PROCESSED, DUPLICATE
}
