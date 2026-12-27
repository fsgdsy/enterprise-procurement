package com.enterprise.procurement.request.domain.model;

import com.enterprise.procurement.request.domain.enums.ApprovalProcessStatus;
import com.enterprise.procurement.request.domain.enums.ApprovalResult;
import com.enterprise.procurement.request.domain.enums.ApprovalTaskStatus;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 一次提交对应的审批流程实例。每轮审批独立一个实例，节点按固定顺序串行流转，
 * 任意节点驳回则本轮结束，重新提交会开启新的轮次。
 */
public record ApprovalProcessInstance(
    Long id,
    Long purchaseRequestId,
    int roundNo,
    ApprovalProcessStatus status,
    List<ApprovalTask> tasks,
    LocalDateTime startedAt,
    LocalDateTime endedAt) {

    public ApprovalProcessInstance {
        if (purchaseRequestId == null) {
            throw new IllegalArgumentException("申请 ID 不能为空");
        }
        if (roundNo < 1) {
            throw new IllegalArgumentException("审批轮次必须从1开始");
        }
        if (status == null) {
            throw new IllegalArgumentException("审批流程状态不能为空");
        }
        if (tasks == null || tasks.isEmpty() || tasks.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("审批任务不能为空");
        }
        if (startedAt == null) {
            throw new IllegalArgumentException("流程开始时间不能为空");
        }
        tasks = tasks.stream().sorted(Comparator.comparingInt(ApprovalTask::nodeOrder)).toList();
        for (int index = 0; index < tasks.size(); index++) {
            if (tasks.get(index).nodeOrder() != index + 1) {
                throw new IllegalArgumentException("审批任务节点顺序必须连续且从1开始");
            }
        }
        validateState(status, tasks, endedAt);
    }

    public static ApprovalProcessInstance start(
        Long purchaseRequestId, int roundNo, ApprovalChain chain, LocalDateTime now) {
        if (chain == null) {
            throw new IllegalArgumentException("审批链不能为空");
        }
        if (now == null) {
            throw new IllegalArgumentException("流程开始时间不能为空");
        }
        List<ApprovalTask> tasks = new ArrayList<>();
        int order = 1;
        for (ApprovalChainNode node : chain.nodes()) {
            ApprovalTaskStatus status = order == 1 ? ApprovalTaskStatus.ACTIVE : ApprovalTaskStatus.WAITING;
            LocalDateTime activatedAt = order == 1 ? now : null;
            tasks.add(new ApprovalTask(null, order, node.nodeCode(), node.nodeName(),
                node.approverId(), node.approverName(), status, activatedAt, null));
            order++;
        }
        return new ApprovalProcessInstance(null, purchaseRequestId, roundNo,
            ApprovalProcessStatus.IN_PROGRESS, tasks, now, null);
    }

    public Optional<ApprovalTask> activeTask() {
        return tasks.stream().filter(task -> task.status() == ApprovalTaskStatus.ACTIVE).findFirst();
    }

    public ApprovalTransition approve(Long approverId, String comment, LocalDateTime now) {
        ApprovalTask active = requireActiveTaskOwnedBy(approverId);
        requireTime(now);
        List<ApprovalTask> updated = new ArrayList<>(tasks);
        updated.set(active.nodeOrder() - 1, active.approve(now));

        ApprovalTask next = nextWaitingTask(active.nodeOrder(), updated);
        ApprovalProcessStatus nextStatus;
        LocalDateTime nextEndedAt;
        if (next == null) {
            nextStatus = ApprovalProcessStatus.APPROVED;
            nextEndedAt = now;
        } else {
            updated.set(next.nodeOrder() - 1, next.activate(now));
            nextStatus = ApprovalProcessStatus.IN_PROGRESS;
            nextEndedAt = null;
        }
        ApprovalRecord record = new ApprovalRecord(null, purchaseRequestId, active.id(),
            active.approverId(), active.approverName(), ApprovalResult.APPROVED, comment, now);
        ApprovalProcessInstance nextProcess = new ApprovalProcessInstance(id, purchaseRequestId, roundNo,
            nextStatus, updated, startedAt, nextEndedAt);
        return new ApprovalTransition(nextProcess, record);
    }

    public ApprovalTransition reject(Long approverId, String comment, LocalDateTime now) {
        ApprovalTask active = requireActiveTaskOwnedBy(approverId);
        requireTime(now);
        List<ApprovalTask> updated = new ArrayList<>(tasks);
        updated.set(active.nodeOrder() - 1, active.reject(now));
        for (int index = active.nodeOrder(); index < updated.size(); index++) {
            ApprovalTask task = updated.get(index);
            if (task.status() == ApprovalTaskStatus.WAITING) {
                updated.set(index, task.cancel(now));
            }
        }
        ApprovalRecord record = new ApprovalRecord(null, purchaseRequestId, active.id(),
            active.approverId(), active.approverName(), ApprovalResult.REJECTED, comment, now);
        ApprovalProcessInstance nextProcess = new ApprovalProcessInstance(id, purchaseRequestId, roundNo,
            ApprovalProcessStatus.REJECTED, updated, startedAt, now);
        return new ApprovalTransition(nextProcess, record);
    }

    private ApprovalTask requireActiveTaskOwnedBy(Long approverId) {
        if (approverId == null || approverId <= 0) {
            throw new IllegalArgumentException("审批人 ID 不合法");
        }
        if (status != ApprovalProcessStatus.IN_PROGRESS) {
            throw new IllegalStateException("审批流程已结束");
        }
        ApprovalTask active = activeTask()
            .orElseThrow(() -> new IllegalStateException("当前没有待处理的审批任务"));
        if (!active.approverId().equals(approverId)) {
            throw new IllegalStateException("当前审批任务不属于该审批人");
        }
        return active;
    }

    private static ApprovalTask nextWaitingTask(int afterNodeOrder, List<ApprovalTask> tasks) {
        for (int index = afterNodeOrder; index < tasks.size(); index++) {
            ApprovalTask task = tasks.get(index);
            if (task.status() == ApprovalTaskStatus.WAITING) {
                return task;
            }
        }
        return null;
    }

    private static void requireTime(LocalDateTime now) {
        if (now == null) {
            throw new IllegalArgumentException("审批时间不能为空");
        }
    }

    private static void validateState(
        ApprovalProcessStatus status, List<ApprovalTask> tasks, LocalDateTime endedAt) {
        if (status == ApprovalProcessStatus.IN_PROGRESS) {
            if (endedAt != null) {
                throw new IllegalArgumentException("进行中的流程不能有结束时间");
            }
            int activeIndex = -1;
            for (int index = 0; index < tasks.size(); index++) {
                ApprovalTaskStatus taskStatus = tasks.get(index).status();
                if (taskStatus == ApprovalTaskStatus.ACTIVE) {
                    if (activeIndex != -1) {
                        throw new IllegalArgumentException("同一流程只能有一个激活任务");
                    }
                    activeIndex = index;
                }
            }
            if (activeIndex == -1) {
                throw new IllegalArgumentException("进行中的流程必须有一个激活任务");
            }
            for (int index = 0; index < tasks.size(); index++) {
                ApprovalTaskStatus taskStatus = tasks.get(index).status();
                if (index < activeIndex && taskStatus != ApprovalTaskStatus.APPROVED) {
                    throw new IllegalArgumentException("当前节点之前的任务必须已通过");
                }
                if (index > activeIndex && taskStatus != ApprovalTaskStatus.WAITING) {
                    throw new IllegalArgumentException("当前节点之后的任务必须等待激活");
                }
            }
            return;
        }
        if (endedAt == null) {
            throw new IllegalArgumentException("已结束的流程必须有结束时间");
        }
        if (status == ApprovalProcessStatus.APPROVED) {
            if (tasks.stream().anyMatch(task -> task.status() != ApprovalTaskStatus.APPROVED)) {
                throw new IllegalArgumentException("审批通过的流程所有任务必须已通过");
            }
            return;
        }
        int rejectedIndex = -1;
        for (int index = 0; index < tasks.size(); index++) {
            ApprovalTaskStatus taskStatus = tasks.get(index).status();
            if (taskStatus == ApprovalTaskStatus.REJECTED) {
                if (rejectedIndex != -1) {
                    throw new IllegalArgumentException("同一流程只能有一个驳回任务");
                }
                rejectedIndex = index;
            }
        }
        if (rejectedIndex == -1) {
            throw new IllegalArgumentException("驳回的流程必须有一个驳回任务");
        }
        for (int index = 0; index < tasks.size(); index++) {
            ApprovalTaskStatus taskStatus = tasks.get(index).status();
            if (index < rejectedIndex && taskStatus != ApprovalTaskStatus.APPROVED) {
                throw new IllegalArgumentException("驳回节点之前的任务必须已通过");
            }
            if (index > rejectedIndex && taskStatus != ApprovalTaskStatus.CANCELLED) {
                throw new IllegalArgumentException("驳回节点之后的任务必须已取消");
            }
        }
    }
}
