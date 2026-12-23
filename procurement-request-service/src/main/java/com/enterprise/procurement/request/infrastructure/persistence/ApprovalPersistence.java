package com.enterprise.procurement.request.infrastructure.persistence;

import com.enterprise.procurement.request.domain.enums.ApprovalProcessStatus;
import com.enterprise.procurement.request.domain.enums.ApprovalTaskStatus;
import com.enterprise.procurement.request.domain.model.ApprovalChain;
import com.enterprise.procurement.request.domain.model.ApprovalProcessInstance;
import com.enterprise.procurement.request.domain.model.ApprovalRecord;
import com.enterprise.procurement.request.domain.model.ApprovalTask;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.ApprovalProcessInstanceDO;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.ApprovalRecordDO;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.ApprovalRecordDetailDO;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.ApprovalTaskDO;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.ApprovalTodoDO;
import com.enterprise.procurement.request.infrastructure.persistence.mapper.ApprovalProcessInstanceMapper;
import com.enterprise.procurement.request.infrastructure.persistence.mapper.ApprovalRecordMapper;
import com.enterprise.procurement.request.infrastructure.persistence.mapper.ApprovalTaskMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class ApprovalPersistence {
    private final ApprovalProcessInstanceMapper processes;
    private final ApprovalTaskMapper tasks;
    private final ApprovalRecordMapper records;

    public ApprovalPersistence(ApprovalProcessInstanceMapper processes, ApprovalTaskMapper tasks,
                               ApprovalRecordMapper records) {
        this.processes = processes;
        this.tasks = tasks;
        this.records = records;
    }

    @Transactional
    public void startRound(Long purchaseRequestId, ApprovalChain chain, LocalDateTime now) {
        int roundNo = processes.findMaxRoundNo(purchaseRequestId) + 1;
        ApprovalProcessInstance process = ApprovalProcessInstance.start(purchaseRequestId, roundNo, chain, now);
        ApprovalProcessInstanceDO row = new ApprovalProcessInstanceDO();
        row.setPurchaseRequestId(purchaseRequestId);
        row.setRoundNo(roundNo);
        row.setStatus(process.status().name());
        row.setStartedAt(process.startedAt());
        row.setEndedAt(null);
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        processes.insert(row);
        for (ApprovalTask task : process.tasks()) {
            ApprovalTaskDO taskRow = new ApprovalTaskDO();
            taskRow.setProcessInstanceId(row.getId());
            taskRow.setNodeOrder(task.nodeOrder());
            taskRow.setNodeCode(task.nodeCode());
            taskRow.setNodeName(task.nodeName());
            taskRow.setApproverId(task.approverId());
            taskRow.setApproverName(task.approverName());
            taskRow.setStatus(task.status().name());
            taskRow.setActivatedAt(task.activatedAt());
            taskRow.setCompletedAt(task.completedAt());
            taskRow.setCreatedAt(now);
            taskRow.setUpdatedAt(now);
            tasks.insert(taskRow);
        }
    }

    @Transactional(readOnly = true)
    public Optional<ApprovalProcessInstance> findProcessByTaskId(Long taskId) {
        ApprovalTaskDO task = tasks.selectById(taskId);
        if (task == null) {
            return Optional.empty();
        }
        return findProcess(task.getProcessInstanceId());
    }

    @Transactional(readOnly = true)
    public Optional<ApprovalProcessInstance> findProcess(Long processInstanceId) {
        ApprovalProcessInstanceDO row = processes.selectById(processInstanceId);
        if (row == null) {
            return Optional.empty();
        }
        List<ApprovalTask> domainTasks = tasks.findByProcessInstanceId(processInstanceId).stream()
            .map(ApprovalPersistence::toDomainTask).toList();
        return Optional.of(new ApprovalProcessInstance(row.getId(), row.getPurchaseRequestId(),
            row.getRoundNo(), ApprovalProcessStatus.valueOf(row.getStatus()), domainTasks,
            row.getStartedAt(), row.getEndedAt()));
    }

    @Transactional(readOnly = true)
    public Optional<ApprovalProcessInstance> findLatestProcess(Long purchaseRequestId) {
        ApprovalProcessInstanceDO row = processes.findLatestByPurchaseRequestId(purchaseRequestId);
        if (row == null) {
            return Optional.empty();
        }
        return findProcess(row.getId());
    }

    @Transactional
    public void completeActiveTask(Long taskId, Long approverId, ApprovalTaskStatus status, LocalDateTime now) {
        if (tasks.completeActiveTask(taskId, approverId, status.name(), now) != 1) {
            throw new RequestWriteConflictException();
        }
    }

    @Transactional
    public void activateWaitingTask(Long taskId, LocalDateTime now) {
        if (tasks.activateWaitingTask(taskId, now) != 1) {
            throw new RequestWriteConflictException();
        }
    }

    @Transactional
    public void cancelWaitingTasks(Long processInstanceId, LocalDateTime now) {
        tasks.cancelWaitingTasks(processInstanceId, now);
    }

    @Transactional
    public void finishProcess(Long processInstanceId, ApprovalProcessStatus status, LocalDateTime endedAt) {
        if (processes.finish(processInstanceId, status.name(), endedAt, endedAt) != 1) {
            throw new RequestWriteConflictException();
        }
    }

    @Transactional
    public void insertRecord(ApprovalRecord record, LocalDateTime now) {
        ApprovalRecordDO row = new ApprovalRecordDO();
        row.setPurchaseRequestId(record.purchaseRequestId());
        row.setApprovalTaskId(record.approvalTaskId());
        row.setApproverId(record.approverId());
        row.setApproverName(record.approverName());
        row.setResult(record.result().name());
        row.setComment(record.comment());
        row.setApprovedAt(record.approvedAt());
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        records.insert(row);
    }

    @Transactional(readOnly = true)
    public long countTodo(Long approverId) {
        return tasks.countTodoByApproverId(approverId);
    }

    @Transactional(readOnly = true)
    public List<ApprovalTodoDO> findTodo(Long approverId, int offset, int limit) {
        return tasks.findTodoPageByApproverId(approverId, limit, offset);
    }

    @Transactional(readOnly = true)
    public List<ApprovalRecordDetailDO> findRecordDetails(Long purchaseRequestId) {
        return records.findDetailsByPurchaseRequestId(purchaseRequestId);
    }

    @Transactional(readOnly = true)
    public boolean isApproverOfRequest(Long purchaseRequestId, Long approverId) {
        return tasks.countByRequestAndApprover(purchaseRequestId, approverId) > 0;
    }

    private static ApprovalTask toDomainTask(ApprovalTaskDO row) {
        return new ApprovalTask(row.getId(), row.getNodeOrder(), row.getNodeCode(), row.getNodeName(),
            row.getApproverId(), row.getApproverName(), ApprovalTaskStatus.valueOf(row.getStatus()),
            row.getActivatedAt(), row.getCompletedAt());
    }
}
