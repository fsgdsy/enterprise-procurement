package com.enterprise.procurement.request.application.service;

import com.enterprise.procurement.request.application.identity.CurrentUser;
import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;
import com.enterprise.procurement.request.domain.model.PurchaseRequest;
import com.enterprise.procurement.request.domain.model.PurchaseRequestItem;
import com.enterprise.procurement.request.infrastructure.persistence.RequestPersistence;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.PurchaseRequestDO;
import java.util.List;
import org.springframework.stereotype.Service;

/** 采购申请创建、修改、提交用例编排。 */
@Service
public class PurchaseRequestApplicationService {
    private final RequestPersistence persistence;

    public PurchaseRequestApplicationService(RequestPersistence persistence) {
        this.persistence = persistence;
    }

    public PurchaseRequestCreated create(String reason, List<PurchaseRequestItem> items, CurrentUser currentUser) {
        PurchaseRequest draft = PurchaseRequest.draft(reason, items);
        PurchaseRequestDO header = new PurchaseRequestDO();
        header.setApplicantId(currentUser.userId());
        header.setApplicantName(currentUser.username());
        header.setDepartmentId(currentUser.departmentId());
        header.setDepartmentName(currentUser.departmentName());
        Long id = persistence.create(header, draft);
        return new PurchaseRequestCreated(id, header.getRequestNo(), draft.status());
    }

    public void replace(Long id, String reason, List<PurchaseRequestItem> items, CurrentUser currentUser) {
        requireOwner(id, currentUser);
        persistence.replace(id, reason, items);
    }

    public PurchaseRequestStatus submit(Long id, CurrentUser currentUser) {
        requireOwner(id, currentUser);
        persistence.submit(id);
        return PurchaseRequestStatus.PENDING_APPROVAL;
    }

    private void requireOwner(Long id, CurrentUser currentUser) {
        Long applicantId = persistence.findApplicantId(id);
        if (!applicantId.equals(currentUser.userId())) {
            throw new RequestNotOwnedException();
        }
    }
}
