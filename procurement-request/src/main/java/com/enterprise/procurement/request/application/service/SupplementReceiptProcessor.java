package com.enterprise.procurement.request.application.service;

import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;
import com.enterprise.procurement.request.domain.model.SupplementRequest;
import com.enterprise.procurement.request.infrastructure.persistence.RequestNotFoundException;
import com.enterprise.procurement.request.infrastructure.persistence.RequestPersistence;
import com.enterprise.procurement.request.infrastructure.persistence.SupplementPersistence;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.PurchaseRequestDO;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 在独立本地事务中写入补充要求并更新申请状态；唯一键冲突会向上抛出以回滚整个事务。 */
@Service
public class SupplementReceiptProcessor {
    private final SupplementPersistence supplementPersistence;
    private final RequestPersistence requestPersistence;

    public SupplementReceiptProcessor(SupplementPersistence supplementPersistence,
                                      RequestPersistence requestPersistence) {
        this.supplementPersistence = supplementPersistence;
        this.requestPersistence = requestPersistence;
    }

    @Transactional
    public void process(SupplementRequiredCommand command, String missingItemsJson, LocalDateTime now) {
        PurchaseRequestDO header;
        try {
            header = requestPersistence.findHeader(command.purchaseRequestId());
        } catch (RequestNotFoundException exception) {
            throw new SupplementEventRejectedException("采购申请不存在：" + command.purchaseRequestId(), exception);
        }
        PurchaseRequestStatus status = PurchaseRequestStatus.valueOf(header.getStatus());
        if (!status.acceptsSupplement()) {
            throw new SupplementEventRejectedException("申请当前状态不允许补充：" + status);
        }
        SupplementRequest supplement = SupplementRequest.pending(command.purchaseRequestId(),
            command.procurementTaskId(), command.eventId(), command.reason(), missingItemsJson);
        supplementPersistence.insert(supplement, now);
        requestPersistence.markSupplementRequired(command.purchaseRequestId(), now);
    }
}
