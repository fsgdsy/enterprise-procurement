package com.enterprise.procurement.purchase.application.service;

import com.enterprise.procurement.common.error.BusinessException;
import com.enterprise.procurement.common.error.ErrorCode;
import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.identity.api.Role;
import com.enterprise.procurement.purchase.domain.enums.ReceiptAcceptanceStatus;
import com.enterprise.procurement.purchase.domain.model.AcceptanceRecord;
import com.enterprise.procurement.purchase.infrastructure.persistence.AcceptanceRecordPersistence;
import com.enterprise.procurement.purchase.infrastructure.persistence.ReceiptRecordPersistence;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 验收记录用例，负责校验收货数量并完成单条收货记录的验收。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AcceptanceRecordService {
    private final ReceiptRecordPersistence receiptRecordPersistence;
    private final AcceptanceRecordPersistence acceptanceRecordPersistence;

    /** 校验验货数量并写入验收记录，同时把收货记录置为已验收。 */
    @Transactional
    public AcceptanceRecordPersistence.SavedAcceptance create(Long receiptRecordId, AcceptanceRecord record,
                                                               CurrentUser currentUser) {
        if (!currentUser.hasRole(Role.ACCEPTANCE_STAFF)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅验收人员可以提交验收记录");
        }
        if (record == null || !record.receiptRecordId().equals(receiptRecordId)) {
            throw new IllegalArgumentException("验收记录与收货记录不匹配");
        }
        ReceiptRecordPersistence.ReceiptView receipt = receiptRecordPersistence.findById(receiptRecordId)
            .orElseThrow(ReceiptRecordNotFoundException::new);
        if (receipt.acceptanceStatus() != ReceiptAcceptanceStatus.PENDING_ACCEPTANCE) {
            throw new BusinessException(ErrorCode.STATE_CONFLICT, "收货记录已验收，不能重复验收");
        }
        if (record.inspectedQuantity().compareTo(receipt.receivedQuantity()) != 0) {
            throw new IllegalArgumentException("验货数量必须等于对应收货记录的实际收货数量");
        }
        if (!receiptRecordPersistence.markAccepted(receiptRecordId)) {
            throw new BusinessException(ErrorCode.STATE_CONFLICT, "收货记录验收状态已变化，请刷新后重试");
        }
        AcceptanceRecordPersistence.SavedAcceptance saved = acceptanceRecordPersistence.create(record);
        log.info("验收记录提交成功 receiptId={}, acceptanceRecordId={}, operatorId={}",
            receiptRecordId, saved.acceptanceRecordId(), currentUser.userId());
        return saved;
    }
}
