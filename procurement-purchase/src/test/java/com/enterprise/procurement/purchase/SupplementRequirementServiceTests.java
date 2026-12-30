package com.enterprise.procurement.purchase;

import com.enterprise.procurement.common.error.BusinessException;
import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.identity.api.Role;
import com.enterprise.procurement.purchase.application.service.SupplementRequirementService;
import com.enterprise.procurement.purchase.domain.enums.PurchaseTaskStatus;
import com.enterprise.procurement.purchase.infrastructure.persistence.PurchaseTaskPersistence;
import com.enterprise.procurement.request.api.PurchaseRequestSupplementService;
import com.enterprise.procurement.request.api.SupplementRequirementCommand;
import com.enterprise.procurement.request.api.SupplementRequirementCommand.MissingItem;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 提交补充要求用例测试。 */
class SupplementRequirementServiceTests {
    private final PurchaseTaskPersistence taskPersistence = mock(PurchaseTaskPersistence.class);
    private final PurchaseRequestSupplementService requestSupplementService =
        mock(PurchaseRequestSupplementService.class);
    private final SupplementRequirementService service = new SupplementRequirementService(
        taskPersistence, requestSupplementService);
    private final CurrentUser procurement = new CurrentUser(2005L, "采购员", Role.PROCUREMENT_STAFF);

    /** 待处理任务提交补充要求时先更新任务状态再同步写入需求申请。 */
    @Test
    void pendingTaskSubmitsSupplementSynchronously() {
        when(taskPersistence.findStateById(5001L)).thenReturn(Optional.of(new PurchaseTaskPersistence.TaskState(
            5001L, 1001L, 1, PurchaseTaskStatus.PENDING_PROCESSING)));
        when(taskPersistence.markSupplementRequired(5001L)).thenReturn(true);

        service.submit(5001L, "采购申请信息不完整", missingItems(), procurement);

        verify(taskPersistence).markSupplementRequired(5001L);
        ArgumentCaptor<SupplementRequirementCommand> captor =
            ArgumentCaptor.forClass(SupplementRequirementCommand.class);
        verify(requestSupplementService).requireSupplement(captor.capture());
        assertEquals(1001L, captor.getValue().purchaseRequestId());
        assertEquals(5001L, captor.getValue().procurementTaskId());
        assertEquals("采购申请信息不完整", captor.getValue().reason());
        assertEquals(1, captor.getValue().missingItems().size());
    }

    /** 已完成任务不允许提交补充要求且不调用需求模块。 */
    @Test
    void completedTaskIsRejectedWithoutRequestCall() {
        when(taskPersistence.findStateById(5001L)).thenReturn(Optional.of(new PurchaseTaskPersistence.TaskState(
            5001L, 1001L, 1, PurchaseTaskStatus.COMPLETED)));
        when(taskPersistence.markSupplementRequired(5001L)).thenReturn(false);

        assertThrows(BusinessException.class,
            () -> service.submit(5001L, "采购申请信息不完整", missingItems(), procurement));

        verify(requestSupplementService, never()).requireSupplement(org.mockito.ArgumentMatchers.any());
    }

    /** 构造一条缺失信息列表。 */
    private static List<MissingItem> missingItems() {
        return List.of(new MissingItem("quantity", "请确认采购数量"));
    }
}
