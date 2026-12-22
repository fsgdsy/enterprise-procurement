package com.enterprise.procurement.request.domain.model;

import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;
import java.util.List;

public record PurchaseRequest(String reason, List<PurchaseRequestItem> items, PurchaseRequestStatus status) {
    public PurchaseRequest {
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw new IllegalArgumentException("申请原因不能为空且不能超过500个字符");
        }
        if (items == null || items.isEmpty() || items.stream().anyMatch(item -> item == null)) {
            throw new IllegalArgumentException("申请明细不能为空");
        }
        items = List.copyOf(items);
        if (status == null) {
            throw new IllegalArgumentException("申请状态不能为空");
        }
    }

    public static PurchaseRequest draft(String reason, List<PurchaseRequestItem> items) {
        return new PurchaseRequest(reason, items, PurchaseRequestStatus.DRAFT);
    }

    public PurchaseRequest replaceContent(String newReason, List<PurchaseRequestItem> newItems) {
        if (!status.editable()) {
            throw new IllegalStateException("当前状态不允许修改");
        }
        return new PurchaseRequest(newReason, newItems, status);
    }

    public PurchaseRequest submit() {
        if (!status.submittable()) {
            throw new IllegalStateException("当前状态不允许提交");
        }
        // 构造时已保证原因和明细有效，提交只检查状态及当前内容的完整性。
        return new PurchaseRequest(reason, items, PurchaseRequestStatus.PENDING_APPROVAL);
    }
}