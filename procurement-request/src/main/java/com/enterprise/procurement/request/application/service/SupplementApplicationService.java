package com.enterprise.procurement.request.application.service;

import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.request.api.PurchaseRequestSupplementService;
import com.enterprise.procurement.request.api.SupplementRequirementCommand;
import com.enterprise.procurement.request.api.SupplementRequirementRejectedException;
import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;
import com.enterprise.procurement.request.domain.enums.SupplementRequestStatus;
import com.enterprise.procurement.request.domain.model.SupplementRequest;
import com.enterprise.procurement.request.infrastructure.persistence.RequestNotFoundException;
import com.enterprise.procurement.request.infrastructure.persistence.RequestPersistence;
import com.enterprise.procurement.request.infrastructure.persistence.RequestWriteConflictException;
import com.enterprise.procurement.request.infrastructure.persistence.SupplementPersistence;
import com.enterprise.procurement.request.infrastructure.persistence.dataobject.PurchaseRequestDO;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** 需求模块补充要求的同步写入及申请人确认用例。 */
@Service
public class SupplementApplicationService implements PurchaseRequestSupplementService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final SupplementPersistence supplementPersistence;
    private final RequestPersistence requestPersistence;
    private final JsonMapper json;

    /** 注入补充要求持久化、申请持久化和 JSON 序列化组件。 */
    public SupplementApplicationService(SupplementPersistence supplementPersistence,
                                        RequestPersistence requestPersistence,
                                        JsonMapper json) {
        this.supplementPersistence = supplementPersistence;
        this.requestPersistence = requestPersistence;
        this.json = json;
    }

    /** 同步写入补充要求并将申请置为待补充，任一步失败抛出异常回滚外层事务。 */
    @Override
    @Transactional
    public void requireSupplement(SupplementRequirementCommand command) {
        if (command == null) {
            throw new IllegalArgumentException("补充要求不能为空");
        }
        PurchaseRequestDO header;
        try {
            header = requestPersistence.findHeader(command.purchaseRequestId());
        } catch (RequestNotFoundException exception) {
            throw new SupplementRequirementRejectedException("采购申请不存在：" + command.purchaseRequestId());
        }
        PurchaseRequestStatus status = PurchaseRequestStatus.valueOf(header.getStatus());
        if (!status.acceptsSupplement()) {
            throw new SupplementRequirementRejectedException("申请当前状态不允许补充：" + status);
        }
        String missingItemsJson = json.writeValueAsString(command.missingItems());
        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);
        SupplementRequest supplement = SupplementRequest.pending(command.purchaseRequestId(),
            command.procurementTaskId(), command.reason(), missingItemsJson);
        supplementPersistence.insert(supplement, now);
        try {
            requestPersistence.markSupplementRequired(command.purchaseRequestId(), now);
        } catch (RequestWriteConflictException exception) {
            throw new SupplementRequirementRejectedException("申请状态已变化，请刷新后重试");
        }
    }

    /** 申请人确认自己申请下的补充要求，完成后记录完成时间。 */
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
