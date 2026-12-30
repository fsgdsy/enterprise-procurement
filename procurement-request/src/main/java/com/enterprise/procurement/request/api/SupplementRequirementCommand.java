package com.enterprise.procurement.request.api;

import java.util.List;
import java.util.Objects;

/** 采购模块向需求模块同步提交补充要求的内部命令。 */
public record SupplementRequirementCommand(
    Long purchaseRequestId,
    Long procurementTaskId,
    String reason,
    List<MissingItem> missingItems) {

    /** 校验补充要求字段并复制缺失信息列表。 */
    public SupplementRequirementCommand {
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

    /** 单条缺失信息，包含字段名和补充说明。 */
    public record MissingItem(String field, String description) {

        /** 校验字段名和补充说明非空且长度合法。 */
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
