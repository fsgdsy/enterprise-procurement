package com.enterprise.procurement.purchase.interfaces.dto.request;

import com.enterprise.procurement.request.api.SupplementRequirementCommand.MissingItem;
import java.util.List;
import java.util.Objects;

/** 提交补充要求接口的请求体。 */
public record SupplementRequirementRequestDto(String reason, List<MissingItemRequestDto> missingItems) {

    /** 把请求中的缺失项转换成需求模块内部命令使用的缺失项。 */
    public List<MissingItem> toMissingItems() {
        if (missingItems == null || missingItems.isEmpty()
            || missingItems.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("补充内容不能为空");
        }
        return missingItems.stream()
            .map(item -> new MissingItem(item.field(), item.description()))
            .toList();
    }

    /** 单条缺失信息请求项，包含字段名和补充说明。 */
    public record MissingItemRequestDto(String field, String description) {
    }
}
