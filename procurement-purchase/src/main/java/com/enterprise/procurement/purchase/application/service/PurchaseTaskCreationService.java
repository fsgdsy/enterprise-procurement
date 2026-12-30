package com.enterprise.procurement.purchase.application.service;

import com.enterprise.procurement.purchase.domain.enums.PurchaseTaskStatus;
import com.enterprise.procurement.purchase.domain.model.PurchaseTask;
import com.enterprise.procurement.purchase.domain.model.PurchaseTaskItem;
import com.enterprise.procurement.purchase.infrastructure.persistence.PurchaseTaskPersistence;
import com.enterprise.procurement.request.api.PurchaseRequestItemView;
import com.enterprise.procurement.request.api.PurchaseRequestQueryService;
import com.enterprise.procurement.request.api.PurchaseRequestView;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/** 采购任务创建用例，处理审批通过消息的新建与补充后刷新。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PurchaseTaskCreationService {
    private final PurchaseRequestQueryService purchaseRequestQueryService;
    private final PurchaseTaskPersistence purchaseTaskPersistence;

    /** 处理审批通过消息：无任务时创建，补充后高轮次通过时刷新，其余情况忽略。 */
    public PurchaseTaskReceiveOutcome receiveApproved(PurchaseRequestApprovedCommand command) {
        Optional<PurchaseTaskPersistence.TaskState> existing =
            purchaseTaskPersistence.findStateByPurchaseRequestId(command.purchaseRequestId());
        if (existing.isPresent()) {
            return handleExisting(existing.get(), command);
        }
        PurchaseRequestView request = loadApprovedRequest(command);
        if (request == null) {
            return PurchaseTaskReceiveOutcome.IGNORED;
        }
        PurchaseTask task = PurchaseTask.create(command.purchaseRequestId(), command.approvalRound(),
            toTaskItems(request));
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

    /** 处理任务已存在的情况：仅补充状态下的更高审批轮次允许刷新，其余消息忽略。 */
    private PurchaseTaskReceiveOutcome handleExisting(PurchaseTaskPersistence.TaskState task,
                                                      PurchaseRequestApprovedCommand command) {
        if (command.approvalRound() <= task.approvalRound()) {
            PurchaseTaskReceiveOutcome outcome = command.approvalRound() == task.approvalRound()
                ? PurchaseTaskReceiveOutcome.ALREADY_EXISTS : PurchaseTaskReceiveOutcome.IGNORED;
            log.info("采购任务已存在且审批轮次未前进，忽略审批通过消息 eventId={}, purchaseRequestId={}, "
                    + "eventRound={}, taskRound={}", command.eventId(), command.purchaseRequestId(),
                command.approvalRound(), task.approvalRound());
            return outcome;
        }
        if (task.status() != PurchaseTaskStatus.SUPPLEMENT_REQUIRED) {
            log.info("采购任务不在待补充状态，忽略更高轮次审批通过消息 eventId={}, purchaseRequestId={}, status={}",
                command.eventId(), command.purchaseRequestId(), task.status());
            return PurchaseTaskReceiveOutcome.IGNORED;
        }
        PurchaseRequestView request = loadApprovedRequest(command);
        if (request == null) {
            return PurchaseTaskReceiveOutcome.IGNORED;
        }
        boolean refreshed = purchaseTaskPersistence.refresh(task.taskId(), task.approvalRound(),
            command.approvalRound(), toTaskItems(request));
        if (!refreshed) {
            log.info("采购任务轮次已变化，忽略审批通过消息 eventId={}, purchaseRequestId={}",
                command.eventId(), command.purchaseRequestId());
            return PurchaseTaskReceiveOutcome.IGNORED;
        }
        log.info("采购任务补充后刷新成功 eventId={}, purchaseRequestId={}, taskId={}, approvalRound={}",
            command.eventId(), command.purchaseRequestId(), task.taskId(), command.approvalRound());
        return PurchaseTaskReceiveOutcome.REFRESHED;
    }

    /** 查询申请并校验状态为已通过且审批轮次一致，不满足时返回空。 */
    private PurchaseRequestView loadApprovedRequest(PurchaseRequestApprovedCommand command) {
        PurchaseRequestView request = purchaseRequestQueryService.findById(command.purchaseRequestId())
            .orElseThrow(() -> new IllegalStateException("采购申请不存在：" + command.purchaseRequestId()));
        if (!"APPROVED".equals(request.status())) {
            log.info("采购申请状态不是已通过，忽略审批通过消息 eventId={}, purchaseRequestId={}, status={}",
                command.eventId(), command.purchaseRequestId(), request.status());
            return null;
        }
        Integer requestRound = request.approvalRound();
        if (requestRound == null || requestRound != command.approvalRound()) {
            log.info("采购申请审批轮次不一致，忽略审批通过消息 eventId={}, purchaseRequestId={}, "
                    + "eventRound={}, requestRound={}", command.eventId(), command.purchaseRequestId(),
                command.approvalRound(), requestRound);
            return null;
        }
        return request;
    }

    /** 把需求模块的申请明细视图转换成采购任务项领域对象。 */
    private static List<PurchaseTaskItem> toTaskItems(PurchaseRequestView request) {
        return request.items().stream()
            .map(PurchaseTaskCreationService::toTaskItem)
            .toList();
    }

    /** 把单条申请明细视图转换成采购任务项领域对象。 */
    private static PurchaseTaskItem toTaskItem(PurchaseRequestItemView item) {
        return new PurchaseTaskItem(item.itemName(), item.specification(), item.quantity(), item.unit());
    }
}
