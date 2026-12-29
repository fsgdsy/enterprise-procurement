package com.enterprise.procurement.purchase.application.service;

import com.enterprise.procurement.purchase.domain.model.PurchaseTask;
import com.enterprise.procurement.purchase.domain.model.PurchaseTaskItem;
import com.enterprise.procurement.purchase.infrastructure.persistence.PurchaseTaskPersistence;
import com.enterprise.procurement.request.api.PurchaseRequestItemView;
import com.enterprise.procurement.request.api.PurchaseRequestQueryService;
import com.enterprise.procurement.request.api.PurchaseRequestView;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/** 采购任务创建用例，处理审批通过消息并首次创建采购任务。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PurchaseTaskCreationService {
    private final PurchaseRequestQueryService purchaseRequestQueryService;
    private final PurchaseTaskPersistence purchaseTaskPersistence;

    /** 处理审批通过消息：已存在或过期消息忽略，符合条件时创建任务和任务项。 */
    public PurchaseTaskReceiveOutcome receiveApproved(PurchaseRequestApprovedCommand command) {
        if (purchaseTaskPersistence.existsByPurchaseRequestId(command.purchaseRequestId())) {
            log.info("采购任务已存在，忽略审批通过消息 eventId={}, purchaseRequestId={}",
                command.eventId(), command.purchaseRequestId());
            return PurchaseTaskReceiveOutcome.ALREADY_EXISTS;
        }
        PurchaseRequestView request = purchaseRequestQueryService.findById(command.purchaseRequestId())
            .orElseThrow(() -> new IllegalStateException("采购申请不存在：" + command.purchaseRequestId()));
        if (!"APPROVED".equals(request.status())) {
            log.info("采购申请状态不是已通过，忽略审批通过消息 eventId={}, purchaseRequestId={}, status={}",
                command.eventId(), command.purchaseRequestId(), request.status());
            return PurchaseTaskReceiveOutcome.IGNORED;
        }
        Integer requestRound = request.approvalRound();
        if (requestRound == null || requestRound != command.approvalRound()) {
            log.info("采购申请审批轮次不一致，忽略过期消息 eventId={}, purchaseRequestId={}, eventRound={}, requestRound={}",
                command.eventId(), command.purchaseRequestId(), command.approvalRound(), requestRound);
            return PurchaseTaskReceiveOutcome.IGNORED;
        }
        PurchaseTask task = PurchaseTask.create(command.purchaseRequestId(), command.approvalRound(),
            request.items().stream().map(PurchaseTaskCreationService::toTaskItem).toList());
        try {
            purchaseTaskPersistence.create(task);
        } catch (DuplicateKeyException exception) {
            log.info("采购任务并发重复创建，忽略审批通过消息 eventId={}, purchaseRequestId={}",
                command.eventId(), command.purchaseRequestId());
            return PurchaseTaskReceiveOutcome.ALREADY_EXISTS;
        }
        log.info("采购任务创建成功 eventId={}, purchaseRequestId={}, approvalRound={}",
            command.eventId(), command.purchaseRequestId(), command.approvalRound());
        return PurchaseTaskReceiveOutcome.CREATED;
    }

    /** 把需求模块的申请明细视图转换成采购任务项领域对象。 */
    private static PurchaseTaskItem toTaskItem(PurchaseRequestItemView item) {
        return new PurchaseTaskItem(item.itemName(), item.specification(), item.quantity(), item.unit());
    }
}
