package com.enterprise.procurement.purchase.application.service;

import com.enterprise.procurement.common.error.BusinessException;
import com.enterprise.procurement.common.error.ErrorCode;
import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.identity.api.Role;
import com.enterprise.procurement.purchase.infrastructure.persistence.PurchaseTaskPersistence;
import com.enterprise.procurement.request.api.PurchaseRequestSupplementService;
import com.enterprise.procurement.request.api.SupplementRequirementCommand;
import com.enterprise.procurement.request.api.SupplementRequirementCommand.MissingItem;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 提交补充要求用例，在同一事务中更新采购任务并同步需求申请。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SupplementRequirementService {
    private final PurchaseTaskPersistence purchaseTaskPersistence;
    private final PurchaseRequestSupplementService purchaseRequestSupplementService;

    /** 校验采购人员与任务状态后提交补充要求，失败时回滚任务状态与需求侧写入。 */
    @Transactional
    public void submit(Long purchaseTaskId, String reason, List<MissingItem> missingItems,
                       CurrentUser currentUser) {
        if (!currentUser.hasRole(Role.PROCUREMENT_STAFF)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅采购人员可以提交补充要求");
        }
        PurchaseTaskPersistence.TaskState task = purchaseTaskPersistence.findStateById(purchaseTaskId)
            .orElseThrow(PurchaseTaskNotFoundException::new);
        SupplementRequirementCommand command = new SupplementRequirementCommand(
            task.purchaseRequestId(), task.taskId(), reason, missingItems);
        if (!purchaseTaskPersistence.markSupplementRequired(purchaseTaskId)) {
            throw new BusinessException(ErrorCode.STATE_CONFLICT, "采购任务当前状态不允许提交补充要求，请刷新后重试");
        }
        purchaseRequestSupplementService.requireSupplement(command);
        log.info("补充要求提交成功 purchaseTaskId={}, purchaseRequestId={}, operatorId={}",
            purchaseTaskId, task.purchaseRequestId(), currentUser.userId());
    }
}
