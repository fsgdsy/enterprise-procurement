package com.enterprise.procurement.request.domain.model;

import com.enterprise.procurement.request.domain.enums.SupplementRequestStatus;
import java.time.LocalDateTime;

/** 采购处理服务提出的补充要求，申请人确认完成后写入完成时间。 */
public record SupplementRequest(
    Long id,
    Long purchaseRequestId,
    Long procurementTaskId,
    String reason,
    String missingItems,
    SupplementRequestStatus status,
    LocalDateTime completedAt) {

    /** 校验补充要求字段与状态、完成时间的一致性。 */
    public SupplementRequest {
        if (purchaseRequestId == null) {
            throw new IllegalArgumentException("申请 ID 不能为空");
        }
        if (procurementTaskId == null || procurementTaskId <= 0) {
            throw new IllegalArgumentException("采购任务 ID 不合法");
        }
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw new IllegalArgumentException("补充原因不能为空且不能超过500个字符");
        }
        if (missingItems == null || missingItems.isBlank()) {
            throw new IllegalArgumentException("补充内容不能为空");
        }
        if (status == null) {
            throw new IllegalArgumentException("补充要求状态不能为空");
        }
        if (status == SupplementRequestStatus.PENDING && completedAt != null) {
            throw new IllegalArgumentException("未完成的补充要求不能有完成时间");
        }
        if (status == SupplementRequestStatus.COMPLETED && completedAt == null) {
            throw new IllegalArgumentException("已完成的补充要求必须有完成时间");
        }
    }

    /** 创建待补充状态的补充要求领域对象。 */
    public static SupplementRequest pending(Long purchaseRequestId, Long procurementTaskId,
                                            String reason, String missingItems) {
        return new SupplementRequest(null, purchaseRequestId, procurementTaskId, reason, missingItems,
            SupplementRequestStatus.PENDING, null);
    }

    /** 返回补充完成后的补充要求，已完成时禁止重复确认。 */
    public SupplementRequest complete(LocalDateTime now) {
        if (status == SupplementRequestStatus.COMPLETED) {
            throw new IllegalStateException("补充要求已完成");
        }
        if (now == null) {
            throw new IllegalArgumentException("完成时间不能为空");
        }
        return new SupplementRequest(id, purchaseRequestId, procurementTaskId, reason, missingItems,
            SupplementRequestStatus.COMPLETED, now);
    }
}
