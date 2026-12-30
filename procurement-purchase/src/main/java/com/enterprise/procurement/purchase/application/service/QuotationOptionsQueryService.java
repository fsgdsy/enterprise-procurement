package com.enterprise.procurement.purchase.application.service;

import com.enterprise.procurement.common.error.BusinessException;
import com.enterprise.procurement.common.error.ErrorCode;
import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.identity.api.Role;
import com.enterprise.procurement.purchase.infrastructure.persistence.PurchaseTaskPersistence;
import com.enterprise.procurement.purchase.infrastructure.persistence.QuotationPersistence;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 任务报价选项查询用例，校验采购人员身份并把报价按任务项分组返回。 */
@Service
@RequiredArgsConstructor
public class QuotationOptionsQueryService {
    private final PurchaseTaskPersistence purchaseTaskPersistence;
    private final QuotationPersistence quotationPersistence;

    /** 查询采购任务全部任务项及每个任务项目前的报价候选。 */
    @Transactional(readOnly = true)
    public QuotationOptionsQueryResult query(Long purchaseTaskId, CurrentUser currentUser) {
        if (!currentUser.hasRole(Role.PROCUREMENT_STAFF)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅采购人员可以查询任务报价选项");
        }
        PurchaseTaskPersistence.TaskDetail task = purchaseTaskPersistence.findDetailById(purchaseTaskId)
            .orElseThrow(PurchaseTaskNotFoundException::new);
        Map<Long, List<QuotationPersistence.QuotationOption>> optionsByTaskItemId = new HashMap<>();
        for (QuotationPersistence.QuotationOption option : quotationPersistence.findOptionsByTaskId(purchaseTaskId)) {
            optionsByTaskItemId.computeIfAbsent(option.purchaseTaskItemId(), key -> new ArrayList<>()).add(option);
        }
        List<QuotationOptionsQueryResult.ItemOptionsResult> items = new ArrayList<>();
        for (PurchaseTaskPersistence.TaskItemDetail taskItem : task.items()) {
            List<QuotationOptionsQueryResult.QuotationOptionResult> options = optionsByTaskItemId
                .getOrDefault(taskItem.id(), List.of())
                .stream()
                .map(QuotationOptionsQueryService::toOptionResult)
                .toList();
            items.add(new QuotationOptionsQueryResult.ItemOptionsResult(taskItem.id(), taskItem.itemName(),
                taskItem.specification(), taskItem.quantity(), taskItem.unit(), options));
        }
        return new QuotationOptionsQueryResult(task.taskId(), task.status(), List.copyOf(items));
    }

    /** 把报价候选只读行转换成应用层查询结果。 */
    private static QuotationOptionsQueryResult.QuotationOptionResult toOptionResult(
        QuotationPersistence.QuotationOption option) {
        return new QuotationOptionsQueryResult.QuotationOptionResult(option.quotationId(),
            option.quotationItemId(), option.supplierId(), option.quotedQuantity(), option.unitPrice(),
            option.deliveryTerms());
    }
}
