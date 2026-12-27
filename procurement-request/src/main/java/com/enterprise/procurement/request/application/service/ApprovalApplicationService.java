package com.enterprise.procurement.request.application.service;

import com.enterprise.procurement.request.application.identity.CurrentUser;
import com.enterprise.procurement.request.application.identity.Role;
import com.enterprise.procurement.request.domain.enums.ApprovalProcessStatus;
import com.enterprise.procurement.request.domain.enums.ApprovalResult;
import com.enterprise.procurement.request.domain.enums.ApprovalTaskStatus;
import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;
import com.enterprise.procurement.request.domain.model.ApprovalProcessInstance;
import com.enterprise.procurement.request.domain.model.ApprovalTask;
import com.enterprise.procurement.request.domain.model.ApprovalTransition;
import com.enterprise.procurement.request.infrastructure.persistence.ApprovalPersistence;
import com.enterprise.procurement.request.infrastructure.persistence.RequestPersistence;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.ApprovalTodoDO;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.PurchaseRequestDO;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 审批待办查询及通过、驳回用例编排。 */
@Service
public class ApprovalApplicationService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final ApprovalPersistence approvalPersistence;
    private final RequestPersistence requestPersistence;
    private final OutboxApplicationService outboxApplicationService;

    public ApprovalApplicationService(ApprovalPersistence approvalPersistence,
                                      RequestPersistence requestPersistence,
                                      OutboxApplicationService outboxApplicationService) {
        this.approvalPersistence = approvalPersistence;
        this.requestPersistence = requestPersistence;
        this.outboxApplicationService = outboxApplicationService;
    }

    @Transactional(readOnly = true)
    public PagedResult<ApprovalTodo> listTodo(CurrentUser currentUser, int page, int size) {
        PageQuery query = new PageQuery(page, size);
        if (!currentUser.hasRole(Role.APPROVER)) {
            return new PagedResult<>(List.of(), 0, query.page(), query.size());
        }
        long total = approvalPersistence.countTodo(currentUser.userId());
        List<ApprovalTodo> items = total == 0
            ? List.of()
            : approvalPersistence.findTodo(currentUser.userId(), query.offset(), query.size()).stream()
                .map(ApprovalApplicationService::toTodo).toList();
        return new PagedResult<>(items, total, query.page(), query.size());
    }

    @Transactional
    public ApprovalDecision approve(Long taskId, String comment, CurrentUser currentUser) {
        return decide(taskId, comment, currentUser, true);
    }

    @Transactional
    public ApprovalDecision reject(Long taskId, String comment, CurrentUser currentUser) {
        return decide(taskId, comment, currentUser, false);
    }

    private ApprovalDecision decide(Long taskId, String comment, CurrentUser currentUser, boolean approve) {
        ApprovalProcessInstance process = approvalPersistence.findProcessByTaskId(taskId)
            .orElseThrow(ApprovalTaskNotFoundException::new);
        ApprovalTask task = process.tasks().stream()
            .filter(item -> item.id().equals(taskId))
            .findFirst()
            .orElseThrow(ApprovalTaskNotFoundException::new);
        if (!currentUser.hasRole(Role.APPROVER) || !task.approverId().equals(currentUser.userId())) {
            throw new ForbiddenException("无权处理该审批任务");
        }
        if (task.status() != ApprovalTaskStatus.ACTIVE) {
            throw new IllegalStateException("当前审批任务不可处理");
        }
        PurchaseRequestDO header = requestPersistence.findHeader(process.purchaseRequestId());
        if (!PurchaseRequestStatus.PENDING_APPROVAL.name().equals(header.getStatus())
            || process.status() != ApprovalProcessStatus.IN_PROGRESS) {
            throw new IllegalStateException("申请当前状态不允许审批");
        }

        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);
        ApprovalTransition transition = approve
            ? process.approve(currentUser.userId(), comment, now)
            : process.reject(currentUser.userId(), comment, now);
        ApprovalTaskStatus taskStatus = taskStatusOf(transition.record().result());

        approvalPersistence.completeActiveTask(task.id(), currentUser.userId(), taskStatus, now);
        approvalPersistence.insertRecord(transition.record(), now);

        ApprovalProcessInstance updated = transition.process();
        PurchaseRequestStatus requestStatus;
        if (updated.status() == ApprovalProcessStatus.IN_PROGRESS) {
            ApprovalTask next = updated.activeTask()
                .orElseThrow(() -> new IllegalStateException("缺少下一审批节点"));
            approvalPersistence.activateWaitingTask(next.id(), now);
            requestStatus = PurchaseRequestStatus.PENDING_APPROVAL;
        } else {
            if (updated.status() == ApprovalProcessStatus.REJECTED) {
                approvalPersistence.cancelWaitingTasks(process.id(), now);
            }
            approvalPersistence.finishProcess(process.id(), updated.status(), now);
            requestStatus = updated.status() == ApprovalProcessStatus.APPROVED
                ? PurchaseRequestStatus.APPROVED
                : PurchaseRequestStatus.REJECTED;
            requestPersistence.changeStatus(process.purchaseRequestId(),
                PurchaseRequestStatus.PENDING_APPROVAL, requestStatus, header.getVersion());
            if (updated.status() == ApprovalProcessStatus.APPROVED) {
                outboxApplicationService.appendApproved(
                    process.purchaseRequestId(), process.roundNo(), now);
            }
        }
        return new ApprovalDecision(task.id(), process.purchaseRequestId(), taskStatus, requestStatus);
    }

    private static ApprovalTaskStatus taskStatusOf(ApprovalResult result) {
        return result == ApprovalResult.APPROVED ? ApprovalTaskStatus.APPROVED : ApprovalTaskStatus.REJECTED;
    }

    private static ApprovalTodo toTodo(ApprovalTodoDO row) {
        return new ApprovalTodo(row.getTaskId(), row.getProcessInstanceId(), row.getPurchaseRequestId(),
            row.getRoundNo(), row.getNodeOrder(), row.getNodeCode(), row.getNodeName(), row.getApproverId(),
            row.getApproverName(), row.getActivatedAt(), row.getRequestNo(), row.getApplicantId(),
            row.getApplicantName(), row.getDepartmentId(), row.getDepartmentName(), row.getReason(),
            PurchaseRequestStatus.valueOf(row.getRequestStatus()), row.getSubmittedAt());
    }
}
