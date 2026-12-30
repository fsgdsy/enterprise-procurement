package com.enterprise.procurement.purchase.interfaces.controller;

import com.enterprise.procurement.common.api.ApiResponse;
import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.purchase.application.service.AcceptanceRecordService;
import com.enterprise.procurement.purchase.domain.enums.ReceiptAcceptanceStatus;
import com.enterprise.procurement.purchase.domain.model.AcceptanceRecord;
import com.enterprise.procurement.purchase.infrastructure.persistence.AcceptanceRecordPersistence;
import com.enterprise.procurement.purchase.interfaces.dto.request.AcceptanceRequestDto;
import com.enterprise.procurement.purchase.interfaces.dto.response.AcceptanceResult;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 验收记录接口，供验收人员针对单条收货记录提交验收。 */
@RestController
@RequestMapping("/api/receipts/{receiptId}/acceptance")
@RequiredArgsConstructor
public class AcceptanceRecordController {
    private final AcceptanceRecordService acceptanceRecordService;

    /** 针对指定收货记录提交验收并返回验收结果。 */
    @PostMapping
    public ApiResponse<AcceptanceResult> create(@PathVariable Long receiptId,
                                                @RequestBody AcceptanceRequestDto request,
                                                CurrentUser currentUser) {
        AcceptanceRecordPersistence.SavedAcceptance saved = acceptanceRecordService.create(
            receiptId, request.toDomain(receiptId, currentUser.userId()), currentUser);
        AcceptanceRecord record = saved.record();
        return ApiResponse.success(new AcceptanceResult(saved.acceptanceRecordId(), record.receiptRecordId(),
            ReceiptAcceptanceStatus.ACCEPTED.name(), record.inspectedQuantity(), record.unqualifiedQuantity(),
            record.reason(), record.acceptedAt(), record.acceptedBy()));
    }
}
