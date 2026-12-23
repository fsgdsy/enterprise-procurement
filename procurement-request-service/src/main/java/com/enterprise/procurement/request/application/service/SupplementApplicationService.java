package com.enterprise.procurement.request.application.service;

import com.enterprise.procurement.request.application.identity.CurrentUser;
import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;
import com.enterprise.procurement.request.domain.enums.SupplementRequestStatus;
import com.enterprise.procurement.request.domain.model.SupplementRequest;
import com.enterprise.procurement.request.infrastructure.persistence.RequestPersistence;
import com.enterprise.procurement.request.infrastructure.persistence.SupplementPersistence;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.PurchaseRequestDO;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 申请人确认补充要求完成。 */
@Service
public class SupplementApplicationService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final SupplementPersistence supplementPersistence;
    private final RequestPersistence requestPersistence;

    public SupplementApplicationService(SupplementPersistence supplementPersistence,
                                        RequestPersistence requestPersistence) {
        this.supplementPersistence = supplementPersistence;
        this.requestPersistence = requestPersistence;
    }

    @Transactional
    public SupplementRequestStatus confirm(Long id, CurrentUser currentUser) {
        SupplementRequest supplement = supplementPersistence.findById(id)
            .orElseThrow(SupplementRequestNotFoundException::new);
        Long applicantId = requestPersistence.findApplicantId(supplement.purchaseRequestId());
        if (!applicantId.equals(currentUser.userId())) {
            throw new ForbiddenException("只能确认自己申请下的补充要求");
        }
        PurchaseRequestDO header = requestPersistence.findHeader(supplement.purchaseRequestId());
        if (!PurchaseRequestStatus.SUPPLEMENT_REQUIRED.name().equals(header.getStatus())) {
            throw new IllegalStateException("当前申请状态不允许确认补充要求");
        }
        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);
        SupplementRequest completed = supplement.complete(now);
        supplementPersistence.complete(supplement.id(), now);
        return completed.status();
    }
}
