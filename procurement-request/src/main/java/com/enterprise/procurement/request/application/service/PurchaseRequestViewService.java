package com.enterprise.procurement.request.application.service;

import com.enterprise.procurement.request.api.PurchaseRequestItemView;
import com.enterprise.procurement.request.api.PurchaseRequestQueryService;
import com.enterprise.procurement.request.api.PurchaseRequestView;
import com.enterprise.procurement.request.domain.model.ApprovalProcessInstance;
import com.enterprise.procurement.request.domain.model.PurchaseRequestItem;
import com.enterprise.procurement.request.infrastructure.persistence.ApprovalPersistence;
import com.enterprise.procurement.request.infrastructure.persistence.RequestNotFoundException;
import com.enterprise.procurement.request.infrastructure.persistence.RequestPersistence;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.PurchaseRequestDO;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** 采购申请内部查询接口实现，按申请 ID 组装当前申请视图。 */
@Service
public class PurchaseRequestViewService implements PurchaseRequestQueryService {
    private final RequestPersistence requestPersistence;
    private final ApprovalPersistence approvalPersistence;

    /** 注入申请持久化和审批持久化组件。 */
    public PurchaseRequestViewService(RequestPersistence requestPersistence,
                                      ApprovalPersistence approvalPersistence) {
        this.requestPersistence = requestPersistence;
        this.approvalPersistence = approvalPersistence;
    }

    /** 按申请 ID 查询申请基本信息、当前审批轮次和全部明细，申请不存在时返回空。 */
    @Override
    public Optional<PurchaseRequestView> findById(Long purchaseRequestId) {
        if (purchaseRequestId == null) {
            return Optional.empty();
        }
        try {
            PurchaseRequestDO header = requestPersistence.findHeader(purchaseRequestId);
            List<PurchaseRequestItemView> items = requestPersistence.findItems(purchaseRequestId).stream()
                .map(PurchaseRequestViewService::toItemView)
                .toList();
            Integer approvalRound = approvalPersistence.findLatestProcess(purchaseRequestId)
                .map(ApprovalProcessInstance::roundNo)
                .orElse(null);
            return Optional.of(new PurchaseRequestView(header.getId(), header.getRequestNo(),
                header.getStatus(), approvalRound, header.getApplicantId(), header.getApplicantName(),
                header.getReason(), items));
        } catch (RequestNotFoundException exception) {
            return Optional.empty();
        }
    }

    /** 把领域申请明细转换成内部查询明细视图。 */
    private static PurchaseRequestItemView toItemView(PurchaseRequestItem item) {
        return new PurchaseRequestItemView(item.itemName(), item.specification(), item.quantity(), item.unit());
    }
}
