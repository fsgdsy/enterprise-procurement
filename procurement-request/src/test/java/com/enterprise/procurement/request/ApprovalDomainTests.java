package com.enterprise.procurement.request;

import com.enterprise.procurement.request.domain.enums.ApprovalProcessStatus;
import com.enterprise.procurement.request.domain.enums.ApprovalResult;
import com.enterprise.procurement.request.domain.enums.ApprovalTaskStatus;
import com.enterprise.procurement.request.domain.model.ApprovalChain;
import com.enterprise.procurement.request.domain.model.ApprovalChainNode;
import com.enterprise.procurement.request.domain.model.ApprovalProcessInstance;
import com.enterprise.procurement.request.domain.model.ApprovalTask;
import com.enterprise.procurement.request.domain.model.ApprovalTransition;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ApprovalDomainTests {
    private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 22, 9, 0);
    private static final LocalDateTime T1 = T0.plusHours(1);
    private static final LocalDateTime T2 = T0.plusHours(2);
    private static final LocalDateTime T3 = T0.plusHours(3);

    @Test
    void startCreatesSequentialTasksWithOnlyFirstActive() {
        ApprovalProcessInstance process = ApprovalProcessInstance.start(100L, 1, chain(), T0);

        assertNull(process.id());
        assertEquals(100L, process.purchaseRequestId());
        assertEquals(1, process.roundNo());
        assertEquals(ApprovalProcessStatus.IN_PROGRESS, process.status());
        assertNull(process.endedAt());
        assertEquals(T0, process.startedAt());
        assertEquals(3, process.tasks().size());

        ApprovalTask first = process.tasks().get(0);
        assertEquals(1, first.nodeOrder());
        assertEquals("DEPT_MANAGER", first.nodeCode());
        assertEquals(ApprovalTaskStatus.ACTIVE, first.status());
        assertEquals(T0, first.activatedAt());
        assertNull(first.completedAt());
        assertEquals(2002L, first.approverId());
        assertEquals("李主管", first.approverName());

        for (int index = 1; index < 3; index++) {
            ApprovalTask waiting = process.tasks().get(index);
            assertEquals(index + 1, waiting.nodeOrder());
            assertEquals(ApprovalTaskStatus.WAITING, waiting.status());
            assertNull(waiting.activatedAt());
            assertNull(waiting.completedAt());
        }
        assertEquals(1, process.activeTask().orElseThrow().nodeOrder());
    }

    @Test
    void approvingIntermediateNodeActivatesNextAndRecordsHistory() {
        ApprovalProcessInstance process = persistedProcess(chain());

        ApprovalTransition transition = process.approve(2002L, "同意", T1);
        ApprovalProcessInstance updated = transition.process();

        assertEquals(ApprovalProcessStatus.IN_PROGRESS, updated.status());
        assertNull(updated.endedAt());
        assertEquals(ApprovalTaskStatus.APPROVED, updated.tasks().get(0).status());
        assertEquals(T1, updated.tasks().get(0).completedAt());
        assertEquals(ApprovalTaskStatus.ACTIVE, updated.tasks().get(1).status());
        assertEquals(T1, updated.tasks().get(1).activatedAt());
        assertEquals(ApprovalTaskStatus.WAITING, updated.tasks().get(2).status());
        assertNull(updated.tasks().get(2).activatedAt());

        var record = transition.record();
        assertNull(record.id());
        assertEquals(100L, record.purchaseRequestId());
        assertEquals(1001L, record.approvalTaskId());
        assertEquals(2002L, record.approverId());
        assertEquals("李主管", record.approverName());
        assertEquals(ApprovalResult.APPROVED, record.result());
        assertEquals("同意", record.comment());
        assertEquals(T1, record.approvedAt());
        // 原对象保持不变，审批通过只产生新状态。
        assertEquals(ApprovalTaskStatus.ACTIVE, process.tasks().get(0).status());
    }

    @Test
    void approvingLastNodeFinishesProcessAsApproved() {
        ApprovalProcessInstance process = persistedProcess(chain())
            .approve(2002L, null, T1).process()
            .approve(2003L, "同意", T2).process();

        ApprovalTransition transition = process.approve(2004L, "最终同意", T3);
        ApprovalProcessInstance finished = transition.process();

        assertEquals(ApprovalProcessStatus.APPROVED, finished.status());
        assertEquals(T3, finished.endedAt());
        assertTrue(finished.tasks().stream().allMatch(task -> task.status() == ApprovalTaskStatus.APPROVED));
        assertTrue(finished.activeTask().isEmpty());
        assertEquals(1003L, transition.record().approvalTaskId());
        assertEquals(2004L, transition.record().approverId());
        assertThrows(IllegalStateException.class, () -> finished.approve(2004L, "重复", T3));
        assertThrows(IllegalStateException.class, () -> finished.reject(2004L, "重复驳回", T3));
    }

    @Test
    void onlyAssignedApproverCanHandleActiveTask() {
        ApprovalProcessInstance process = persistedProcess(chain());

        assertThrows(IllegalStateException.class, () -> process.approve(2003L, "越权", T1));
        assertThrows(IllegalStateException.class, () -> process.reject(2003L, "越权驳回", T1));

        ApprovalProcessInstance atSecondNode = process.approve(2002L, "同意", T1).process();
        assertThrows(IllegalStateException.class, () -> atSecondNode.approve(2002L, "越权", T2));
        assertThrows(IllegalStateException.class, () -> atSecondNode.reject(2002L, "越权驳回", T2));
        assertEquals(ApprovalTaskStatus.ACTIVE, atSecondNode.tasks().get(1).status());
    }

    @Test
    void rejectionCancelsWaitingTasksAndEndsProcess() {
        ApprovalProcessInstance atSecondNode = persistedProcess(chain())
            .approve(2002L, "同意", T1).process();

        ApprovalTransition transition = atSecondNode.reject(2003L, "规格不清", T2);
        ApprovalProcessInstance rejected = transition.process();

        assertEquals(ApprovalProcessStatus.REJECTED, rejected.status());
        assertEquals(T2, rejected.endedAt());
        assertEquals(ApprovalTaskStatus.APPROVED, rejected.tasks().get(0).status());
        assertEquals(ApprovalTaskStatus.REJECTED, rejected.tasks().get(1).status());
        assertEquals(T2, rejected.tasks().get(1).completedAt());
        assertEquals(ApprovalTaskStatus.CANCELLED, rejected.tasks().get(2).status());
        assertNull(rejected.tasks().get(2).activatedAt());
        assertEquals(T2, rejected.tasks().get(2).completedAt());
        assertTrue(rejected.activeTask().isEmpty());

        var record = transition.record();
        assertEquals(1002L, record.approvalTaskId());
        assertEquals(2003L, record.approverId());
        assertEquals("王部长", record.approverName());
        assertEquals(ApprovalResult.REJECTED, record.result());
        assertEquals("规格不清", record.comment());
        assertEquals(T2, record.approvedAt());
        assertThrows(IllegalStateException.class, () -> rejected.approve(2004L, "继续", T3));
    }

    @Test
    void approvalCommentIsOptionalButRejectionCommentIsRequired() {
        ApprovalProcessInstance process = persistedProcess(chain());

        assertThrows(IllegalArgumentException.class, () -> process.reject(2002L, null, T1));
        assertThrows(IllegalArgumentException.class, () -> process.reject(2002L, "   ", T1));
        assertThrows(IllegalArgumentException.class, () -> process.reject(2002L, "x".repeat(501), T1));
        assertThrows(IllegalArgumentException.class, () -> process.approve(2002L, "x".repeat(501), T1));
        assertEquals(ApprovalTaskStatus.ACTIVE, process.tasks().get(0).status());

        ApprovalTransition blankComment = process.approve(2002L, "   ", T1);
        assertNull(blankComment.record().comment());
        assertEquals(ApprovalResult.APPROVED, blankComment.record().result());
    }

    @Test
    void taskStateMachineRejectsIllegalTransitions() {
        ApprovalProcessInstance process = persistedProcess(chain());
        ApprovalTask active = process.tasks().get(0);
        ApprovalTask waiting = process.tasks().get(1);

        assertThrows(IllegalStateException.class, () -> waiting.approve(T1));
        assertThrows(IllegalStateException.class, () -> waiting.reject(T1));
        assertThrows(IllegalStateException.class, () -> active.activate(T1));
        assertThrows(IllegalStateException.class, () -> active.cancel(T1));
        ApprovalTask approved = active.approve(T1);
        assertThrows(IllegalStateException.class, () -> approved.approve(T2));
        assertThrows(IllegalStateException.class, () -> approved.cancel(T2));
        ApprovalTask cancelled = waiting.cancel(T1);
        assertEquals(ApprovalTaskStatus.CANCELLED, cancelled.status());
        assertEquals(T1, cancelled.completedAt());
        assertThrows(IllegalStateException.class, () -> cancelled.activate(T2));
    }

    @Test
    void validatesChainAndProcessInvariants() {
        assertThrows(IllegalArgumentException.class, () -> new ApprovalChain(List.of()));
        ApprovalChainNode node = new ApprovalChainNode("DEPT_MANAGER", "部门主管", 2002L, "李主管");
        assertThrows(IllegalArgumentException.class, () -> new ApprovalChain(List.of(node, node)));
        assertThrows(IllegalArgumentException.class, () -> new ApprovalChainNode("", "部门主管", 2002L, "李主管"));
        assertThrows(IllegalArgumentException.class, () -> new ApprovalChainNode("A", "节点", 0L, "审批人"));
        assertThrows(IllegalArgumentException.class,
            () -> ApprovalProcessInstance.start(100L, 0, chain(), T0));
        assertThrows(IllegalArgumentException.class,
            () -> ApprovalProcessInstance.start(100L, 1, chain(), null));

        ApprovalProcessInstance fresh = persistedProcess(chain());
        List<ApprovalTask> twoActive = new ArrayList<>(fresh.tasks());
        twoActive.set(1, twoActive.get(1).activate(T1));
        assertThrows(IllegalArgumentException.class, () -> new ApprovalProcessInstance(
            500L, 100L, 1, ApprovalProcessStatus.IN_PROGRESS, twoActive, T0, null));
        assertThrows(IllegalArgumentException.class, () -> new ApprovalProcessInstance(
            500L, 100L, 1, ApprovalProcessStatus.APPROVED, fresh.tasks(), T0, T1));
    }

    @Test
    void newRoundStartsFromFirstNodeAgain() {
        ApprovalProcessInstance rejectedRound = persistedProcess(chain())
            .reject(2002L, "重新修改", T1).process();
        assertEquals(ApprovalProcessStatus.REJECTED, rejectedRound.status());

        ApprovalProcessInstance nextRound = ApprovalProcessInstance.start(100L, 2, chain(), T2);
        assertEquals(2, nextRound.roundNo());
        assertEquals(ApprovalProcessStatus.IN_PROGRESS, nextRound.status());
        assertEquals(ApprovalTaskStatus.ACTIVE, nextRound.tasks().get(0).status());
        assertEquals(T2, nextRound.tasks().get(0).activatedAt());
        assertTrue(nextRound.tasks().stream().skip(1)
            .allMatch(task -> task.status() == ApprovalTaskStatus.WAITING));
    }

    private static ApprovalChain chain() {
        return new ApprovalChain(List.of(
            new ApprovalChainNode("DEPT_MANAGER", "部门主管", 2002L, "李主管"),
            new ApprovalChainNode("DEPT_HEAD", "部门负责人", 2003L, "王部长"),
            new ApprovalChainNode("COMPANY_HEAD", "公司负责人", 2004L, "赵总")));
    }

    private static ApprovalProcessInstance persistedProcess(ApprovalChain chain) {
        ApprovalProcessInstance fresh = ApprovalProcessInstance.start(100L, 1, chain, T0);
        List<ApprovalTask> tasks = new ArrayList<>();
        long taskId = 1001L;
        for (ApprovalTask task : fresh.tasks()) {
            tasks.add(new ApprovalTask(taskId++, task.nodeOrder(), task.nodeCode(), task.nodeName(),
                task.approverId(), task.approverName(), task.status(), task.activatedAt(), task.completedAt()));
        }
        return new ApprovalProcessInstance(500L, 100L, 1, fresh.status(), tasks, fresh.startedAt(), null);
    }
}
