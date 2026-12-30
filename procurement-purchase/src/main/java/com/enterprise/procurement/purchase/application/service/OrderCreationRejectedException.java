package com.enterprise.procurement.purchase.application.service;

import java.util.List;

/** 整笔创建订单因部分任务项所选报价的供应商不满足条件而被拒绝。 */
public class OrderCreationRejectedException extends RuntimeException {
    private final Long taskId;
    private final List<RejectedSelection> invalidSelections;

    /** 使用固定提示创建订单报价失效异常。 */
    public OrderCreationRejectedException(Long taskId, List<RejectedSelection> invalidSelections) {
        super("以下任务项所选报价的供应商不满足建单条件，请重新选择报价后再次提交");
        this.taskId = taskId;
        this.invalidSelections = List.copyOf(invalidSelections);
    }

    /** 返回创建失败的任务 ID。 */
    public Long taskId() {
        return taskId;
    }

    /** 返回所有报价失效的任务项选择明细。 */
    public List<RejectedSelection> invalidSelections() {
        return invalidSelections;
    }

    /** 单条报价失效选择，包含任务项、报价明细和供应商状态。 */
    public record RejectedSelection(
        Long purchaseTaskItemId,
        String itemName,
        Long quotationItemId,
        Long supplierId,
        String supplierName,
        String qualificationStatus,
        String cooperationStatus,
        String reason) {
    }
}
