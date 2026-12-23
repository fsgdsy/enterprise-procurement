package com.enterprise.procurement.request.application.service;

import java.util.List;
import java.util.Objects;

/** 接收到采购服务补充要求事件后进入应用层的命令。 */
public record SupplementRequiredCommand(
    String eventId,
    Long purchaseRequestId,
    Long procurementTaskId,
    String reason,
    List<MissingItem> missingItems) {

    public SupplementRequiredCommand {
        if (eventId == null || eventId.isBlank() || eventId.length() > 64) {
            throw new IllegalArgumentException("事件 ID 不能为空且不能超过64个字符");
        }
        if (purchaseRequestId == null || purchaseRequestId <= 0) {
            throw new IllegalArgumentException("申请 ID 不合法");
        }
        if (procurementTaskId == null || procurementTaskId <= 0) {
            throw new IllegalArgumentException("采购任务 ID 不合法");
        }
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw new IllegalArgumentException("补充原因不能为空且不能超过500个字符");
        }
        if (missingItems == null || missingItems.isEmpty()
            || missingItems.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("补充内容不能为空");
        }
        missingItems = List.copyOf(missingItems);
    }

    public record MissingItem(String field, String description) {
        public MissingItem {
            if (field == null || field.isBlank() || field.length() > 64) {
                throw new IllegalArgumentException("补充字段不能为空且不能超过64个字符");
            }
            if (description == null || description.isBlank() || description.length() > 500) {
                throw new IllegalArgumentException("补充说明不能为空且不能超过500个字符");
            }
        }
    }
}
