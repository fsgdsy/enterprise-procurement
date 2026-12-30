package com.enterprise.procurement.purchase;

import com.enterprise.procurement.purchase.application.service.PurchaseRequestApprovedCommand;
import com.enterprise.procurement.purchase.application.service.PurchaseTaskCreationService;
import com.enterprise.procurement.purchase.application.service.PurchaseTaskReceiveOutcome;
import com.enterprise.procurement.purchase.domain.enums.PurchaseTaskStatus;
import com.enterprise.procurement.purchase.domain.model.PurchaseTask;
import com.enterprise.procurement.purchase.domain.model.PurchaseTaskItem;
import com.enterprise.procurement.purchase.infrastructure.persistence.PurchaseTaskPersistence;
import com.enterprise.procurement.request.api.PurchaseRequestItemView;
import com.enterprise.procurement.request.api.PurchaseRequestQueryService;
import com.enterprise.procurement.request.api.PurchaseRequestView;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 审批通过消息创建及补充后刷新采购任务的用例测试。 */
class PurchaseTaskCreationServiceTests {
    private final PurchaseRequestQueryService queryService = mock(PurchaseRequestQueryService.class);
    private final PurchaseTaskPersistence persistence = mock(PurchaseTaskPersistence.class);
    private final PurchaseTaskCreationService service = new PurchaseTaskCreationService(queryService, persistence);

    /** 申请已通过且审批轮次一致时创建待处理任务及其任务项。 */
    @Test
    void approvedRequestCreatesTask() {
        when(persistence.findStateByPurchaseRequestId(1001L)).thenReturn(Optional.empty());
        when(queryService.findById(1001L)).thenReturn(Optional.of(request("APPROVED", 1, "显示器")));

        PurchaseTaskReceiveOutcome outcome = service.receiveApproved(
            new PurchaseRequestApprovedCommand("evt-001", 1001L, 1));

        assertEquals(PurchaseTaskReceiveOutcome.CREATED, outcome);
        ArgumentCaptor<PurchaseTask> captor = ArgumentCaptor.forClass(PurchaseTask.class);
        verify(persistence).create(captor.capture());
        PurchaseTask task = captor.getValue();
        assertEquals(1001L, task.purchaseRequestId());
        assertEquals(1, task.approvalRound());
        assertEquals(PurchaseTaskStatus.PENDING_PROCESSING, task.status());
        assertEquals("显示器", task.items().get(0).itemName());
    }

    /** 申请状态不是已通过时忽略消息，不创建任务。 */
    @Test
    void nonApprovedRequestIsIgnored() {
        when(persistence.findStateByPurchaseRequestId(1001L)).thenReturn(Optional.empty());
        when(queryService.findById(1001L)).thenReturn(Optional.of(request("PENDING_APPROVAL", 1, "显示器")));

        PurchaseTaskReceiveOutcome outcome = service.receiveApproved(
            new PurchaseRequestApprovedCommand("evt-002", 1001L, 1));

        assertEquals(PurchaseTaskReceiveOutcome.IGNORED, outcome);
        verify(persistence, never()).create(any());
    }

    /** 申请当前审批轮次与消息轮次不一致时忽略过期消息。 */
    @Test
    void approvalRoundMismatchIsIgnored() {
        when(persistence.findStateByPurchaseRequestId(1001L)).thenReturn(Optional.empty());
        when(queryService.findById(1001L)).thenReturn(Optional.of(request("APPROVED", 2, "显示器")));

        PurchaseTaskReceiveOutcome outcome = service.receiveApproved(
            new PurchaseRequestApprovedCommand("evt-003", 1001L, 1));

        assertEquals(PurchaseTaskReceiveOutcome.IGNORED, outcome);
        verify(persistence, never()).create(any());
    }

    /** 待补充任务收到更高审批轮次且申请已通过时刷新任务项。 */
    @Test
    void supplementTaskIsRefreshedOnHigherApprovedRound() {
        when(persistence.findStateByPurchaseRequestId(1001L)).thenReturn(Optional.of(taskState(
            5001L, 1001L, 1, PurchaseTaskStatus.SUPPLEMENT_REQUIRED)));
        when(queryService.findById(1001L)).thenReturn(Optional.of(request("APPROVED", 2, "笔记本电脑")));
        when(persistence.refresh(eq(5001L), eq(1), eq(2), any())).thenReturn(true);

        PurchaseTaskReceiveOutcome outcome = service.receiveApproved(
            new PurchaseRequestApprovedCommand("evt-004", 1001L, 2));

        assertEquals(PurchaseTaskReceiveOutcome.REFRESHED, outcome);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<PurchaseTaskItem>> captor = ArgumentCaptor.forClass(List.class);
        verify(persistence).refresh(eq(5001L), eq(1), eq(2), captor.capture());
        assertEquals("笔记本电脑", captor.getValue().get(0).itemName());
    }

    /** 已完成任务收到更高轮次消息时忽略，不删除已有订单和报价。 */
    @Test
    void completedTaskIgnoresHigherApprovedRound() {
        when(persistence.findStateByPurchaseRequestId(1001L)).thenReturn(Optional.of(taskState(
            5001L, 1001L, 1, PurchaseTaskStatus.COMPLETED)));

        PurchaseTaskReceiveOutcome outcome = service.receiveApproved(
            new PurchaseRequestApprovedCommand("evt-005", 1001L, 2));

        assertEquals(PurchaseTaskReceiveOutcome.IGNORED, outcome);
        verify(queryService, never()).findById(any());
        verify(persistence, never()).refresh(any(), anyInt(), anyInt(), any());
    }

    /** 构造指定状态和审批轮次的采购申请查询视图。 */
    private static PurchaseRequestView request(String status, int approvalRound, String itemName) {
        return new PurchaseRequestView(1001L, "PR202612290001", status, approvalRound, 2001L, "张三",
            "办公设备采购", List.of(new PurchaseRequestItemView(itemName, "4K", new BigDecimal("10"), "台")));
    }

    /** 构造指定状态和审批轮次的采购任务状态视图。 */
    private static PurchaseTaskPersistence.TaskState taskState(
        Long taskId, Long purchaseRequestId, int approvalRound, PurchaseTaskStatus status) {
        return new PurchaseTaskPersistence.TaskState(taskId, purchaseRequestId, approvalRound, status);
    }
}
