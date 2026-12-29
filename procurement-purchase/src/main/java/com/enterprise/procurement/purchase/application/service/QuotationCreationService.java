package com.enterprise.procurement.purchase.application.service;

import com.enterprise.procurement.common.error.BusinessException;
import com.enterprise.procurement.common.error.ErrorCode;
import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.identity.api.Role;
import com.enterprise.procurement.purchase.domain.model.Quotation;
import com.enterprise.procurement.purchase.domain.model.QuotationItem;
import com.enterprise.procurement.purchase.infrastructure.persistence.PurchaseTaskPersistence;
import com.enterprise.procurement.purchase.infrastructure.persistence.QuotationPersistence;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/** 报价录入用例，校验采购人员身份、任务项归属和重复任务项后保存报价单。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuotationCreationService {
    private final PurchaseTaskPersistence purchaseTaskPersistence;
    private final QuotationPersistence quotationPersistence;

    /** 录入一份供应商报价单及其全部明细，返回生成的报价单和明细标识。 */
    public QuotationCreationResult create(Quotation quotation, CurrentUser currentUser) {
        if (!currentUser.hasRole(Role.PROCUREMENT_STAFF)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅采购人员可以录入报价");
        }
        Long purchaseTaskId = quotation.purchaseTaskId();
        if (!purchaseTaskPersistence.existsById(purchaseTaskId)) {
            throw new QuotationTaskNotFoundException();
        }
        Set<Long> taskItemIds = Set.copyOf(purchaseTaskPersistence.findItemIds(purchaseTaskId));
        Set<Long> quotedTaskItemIds = new HashSet<>();
        for (QuotationItem item : quotation.items()) {
            if (!taskItemIds.contains(item.purchaseTaskItemId())) {
                throw new IllegalArgumentException("报价明细包含不存在或不属于该采购任务的任务项：" + item.purchaseTaskItemId());
            }
            if (!quotedTaskItemIds.add(item.purchaseTaskItemId())) {
                throw new IllegalArgumentException("同一份报价内任务项不能重复：" + item.purchaseTaskItemId());
            }
        }
        QuotationPersistence.SavedQuotation saved;
        try {
            saved = quotationPersistence.create(quotation);
        } catch (DuplicateKeyException exception) {
            throw new IllegalArgumentException("同一份报价内任务项不能重复", exception);
        }
        log.info("报价录入成功 purchaseTaskId={}, quotationId={}, supplierId={}",
            purchaseTaskId, saved.quotationId(), quotation.supplierId());
        return toResult(quotation, saved);
    }

    /** 把领域报价单和落库标识组装成应用层返回结果。 */
    private static QuotationCreationResult toResult(Quotation quotation,
                                                    QuotationPersistence.SavedQuotation saved) {
        List<QuotationCreationResult.ItemResult> items = new ArrayList<>();
        for (int index = 0; index < quotation.items().size(); index++) {
            QuotationItem item = quotation.items().get(index);
            items.add(new QuotationCreationResult.ItemResult(saved.quotationItemIds().get(index),
                item.purchaseTaskItemId(), item.quotedQuantity(), item.unitPrice(), item.deliveryTerms()));
        }
        return new QuotationCreationResult(saved.quotationId(), quotation.purchaseTaskId(),
            quotation.supplierId(), quotation.quotedAt(), quotation.validUntil(), List.copyOf(items));
    }
}
