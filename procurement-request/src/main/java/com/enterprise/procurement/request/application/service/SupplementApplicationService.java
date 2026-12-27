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
import java.util.Optional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** 申请人确认补充要求完成，以及消费采购服务补充要求事件。 */
@Service
public class SupplementApplicationService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final SupplementPersistence supplementPersistence;
    private final RequestPersistence requestPersistence;
    private final SupplementReceiptProcessor receiptProcessor;
    private final JsonMapper json;

    public SupplementApplicationService(SupplementPersistence supplementPersistence,
                                        RequestPersistence requestPersistence,
                                        SupplementReceiptProcessor receiptProcessor,
                                        JsonMapper json) {
        this.supplementPersistence = supplementPersistence;
        this.requestPersistence = requestPersistence;
        this.receiptProcessor = receiptProcessor;
        this.json = json;
    }

    /**
     * 消费采购服务提出的补充要求事件。先查来源事件做快速幂等，再由独立事务落库，
     * 唯一键冲突在事务外识别为重复事件或事件 ID 冲突。
     */
    public SupplementReceiveOutcome receiveSupplementRequired(SupplementRequiredCommand command) {
        String missingItemsJson = json.writeValueAsString(command.missingItems());
        Optional<SupplementRequest> existing = supplementPersistence.findBySourceEventId(command.eventId());
        if (existing.isPresent()) {
            return duplicateOrConflict(existing.get(), command, missingItemsJson);
        }
        try {
            receiptProcessor.process(command, missingItemsJson, LocalDateTime.now(BUSINESS_ZONE));
            return SupplementReceiveOutcome.PROCESSED;
        } catch (DuplicateKeyException exception) {
            Optional<SupplementRequest> concurrent = supplementPersistence.findBySourceEventId(command.eventId());
            if (concurrent.isEmpty()) {
                throw exception;
            }
            return duplicateOrConflict(concurrent.get(), command, missingItemsJson);
        }
    }

    private static SupplementReceiveOutcome duplicateOrConflict(
        SupplementRequest existing, SupplementRequiredCommand command, String missingItemsJson) {
        boolean sameEvent = existing.purchaseRequestId().equals(command.purchaseRequestId())
            && existing.procurementTaskId().equals(command.procurementTaskId())
            && existing.reason().equals(command.reason())
            && existing.missingItems().equals(missingItemsJson);
        if (!sameEvent) {
            throw new SupplementEventConflictException("事件 ID 已被其他补充要求占用：" + command.eventId());
        }
        return SupplementReceiveOutcome.DUPLICATE;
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
        PurchaseRequestStatus status = PurchaseRequestStatus.valueOf(header.getStatus());
        if (!status.canConfirmSupplement()) {
            throw new IllegalStateException("当前申请状态不允许确认补充要求");
        }
        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);
        SupplementRequest completed = supplement.complete(now);
        supplementPersistence.complete(supplement.id(), now);
        return completed.status();
    }
}
