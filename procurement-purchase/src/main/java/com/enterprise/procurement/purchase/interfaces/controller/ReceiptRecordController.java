package com.enterprise.procurement.purchase.interfaces.controller;

import com.enterprise.procurement.common.api.ApiResponse;
import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.purchase.application.service.ReceiptRecordService;
import com.enterprise.procurement.purchase.domain.model.ReceiptRecord;
import com.enterprise.procurement.purchase.infrastructure.persistence.ReceiptRecordPersistence;
import com.enterprise.procurement.purchase.interfaces.dto.request.ReceiptRequestDto;
import com.enterprise.procurement.purchase.interfaces.dto.response.ReceiptPageResult;
import com.enterprise.procurement.purchase.interfaces.dto.response.ReceiptResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 收货记录接口，供收货或验收人员登记收货及查询收货记录。 */
@RestController
@RequiredArgsConstructor
public class ReceiptRecordController {
    private final ReceiptRecordService receiptRecordService;

    /** 针对指定订单登记一条实际收货记录。 */
    @PostMapping("/api/orders/{orderId}/receipts")
    public ApiResponse<ReceiptResult> create(@PathVariable Long orderId,
                                             @RequestBody ReceiptRequestDto request,
                                             CurrentUser currentUser) {
        ReceiptRecordPersistence.SavedReceipt saved = receiptRecordService.create(
            orderId, request.toDomain(orderId, currentUser.userId()), currentUser);
        ReceiptRecord record = saved.record();
        return ApiResponse.success(new ReceiptResult(saved.receiptId(), record.purchaseOrderId(),
            record.receivedQuantity(), record.isLast(), record.receivedAt(), record.receivedBy(),
            record.acceptanceStatus().name()));
    }

    /** 按验收状态分页查询收货记录。 */
    @GetMapping("/api/receipts")
    public ApiResponse<ReceiptPageResult> query(
        @RequestParam(required = false) String acceptanceStatus,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "10") int size,
        CurrentUser currentUser) {
        ReceiptRecordPersistence.PageData data = receiptRecordService.query(
            acceptanceStatus, page, size, currentUser);
        List<ReceiptResult> items = data.items().stream()
            .map(view -> new ReceiptResult(view.receiptId(), view.purchaseOrderId(), view.receivedQuantity(),
                view.isLast(), view.receivedAt(), view.receivedBy(), view.acceptanceStatus().name()))
            .toList();
        return ApiResponse.success(new ReceiptPageResult(items, data.total(), data.page(), data.size()));
    }
}
