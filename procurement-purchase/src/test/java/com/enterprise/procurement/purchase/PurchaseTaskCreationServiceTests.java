package com.enterprise.procurement.purchase;

import com.enterprise.procurement.purchase.application.service.PurchaseRequestApprovedCommand;
import com.enterprise.procurement.purchase.application.service.PurchaseTaskCreationService;
import com.enterprise.procurement.purchase.application.service.PurchaseTaskReceiveOutcome;
import com.enterprise.procurement.purchase.domain.enums.PurchaseTaskStatus;
import com.enterprise.procurement.purchase.domain.model.PurchaseTask;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 审批通过消息创建采购任务的用例测试。 */
class PurchaseTaskCreationServiceTests {
    private final PurchaseRequestQueryService queryService = mock(PurchaseRequestQueryService.class);
    private final PurchaseTaskPersistence persistence = mock(PurchaseTaskPersistence.class);
    private final PurchaseTaskCreationService service = new PurchaseTaskCreationService(queryService, persistence);

    /** 申请已通过且审批轮次一致时创建待处理任务及其任务项。 */
    @Test
    void approvedRequestCreatesTask() {
        when(persistence.existsByPurchaseRequestId(1001L)).thenReturn(false);
        when(queryService.findById(1001L)).thenReturn(Optional.of(request("APPROVED", 1)));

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
        when(persistence.existsByPurchaseRequestId(1001L)).thenReturn(false);
        when(queryService.findById(1001L)).thenReturn(Optional.of(request("PENDING_APPROVAL", 1)));

        PurchaseTaskReceiveOutcome outcome = service.receiveApproved(
            new PurchaseRequestApprovedCommand("evt-002", 1001L, 1));

        assertEquals(PurchaseTaskReceiveOutcome.IGNORED, outcome);
        verify(persistence, never()).create(any());
    }

    /** 申请当前审批轮次与消息轮次不一致时忽略过期消息。 */
    @Test
    void approvalRoundMismatchIsIgnored() {
        when(persistence.existsByPurchaseRequestId(1001L)).thenReturn(false);
        when(queryService.findById(1001L)).thenReturn(Optional.of(request("APPROVED", 2)));

        PurchaseTaskReceiveOutcome outcome = service.receiveApproved(
            new PurchaseRequestApprovedCommand("evt-003", 1001L, 1));

        assertEquals(PurchaseTaskReceiveOutcome.IGNORED, outcome);
        verify(persistence, never()).create(any());
    }

    /** 构造指定状态和审批轮次的采购申请查询视图。 */
    private static PurchaseRequestView request(String status, int approvalRound) {
        return new PurchaseRequestView(1001L, "PR202612290001", status, approvalRound, 2001L, "张三",
            "办公设备采购", List.of(new PurchaseRequestItemView("显示器", "4K", new BigDecimal("10"), "台")));
    }
}
