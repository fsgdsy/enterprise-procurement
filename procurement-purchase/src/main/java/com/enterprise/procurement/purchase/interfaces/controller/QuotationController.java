package com.enterprise.procurement.purchase.interfaces.controller;

import com.enterprise.procurement.common.api.ApiResponse;
import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.purchase.application.service.QuotationCreationResult;
import com.enterprise.procurement.purchase.application.service.QuotationCreationService;
import com.enterprise.procurement.purchase.domain.model.Quotation;
import com.enterprise.procurement.purchase.interfaces.dto.request.QuotationRequestDto;
import com.enterprise.procurement.purchase.interfaces.dto.response.QuotationResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 采购任务下的报价录入接口。 */
@RestController
@RequestMapping("/api/procurement-tasks/{taskId}/quotations")
@RequiredArgsConstructor
public class QuotationController {
    private final QuotationCreationService quotationCreationService;

    /** 录入一份属于单个供应商的报价单及多个报价明细。 */
    @PostMapping
    public ApiResponse<QuotationResult> create(@PathVariable Long taskId,
                                               @RequestBody QuotationRequestDto request,
                                               CurrentUser currentUser) {
        Quotation quotation = request.toDomain(taskId);
        QuotationCreationResult result = quotationCreationService.create(quotation, currentUser);
        return ApiResponse.success(toResult(result));
    }

    /** 把应用层报价录入结果转换成对外响应。 */
    private static QuotationResult toResult(QuotationCreationResult result) {
        List<QuotationResult.ItemResult> items = result.items().stream()
            .map(item -> new QuotationResult.ItemResult(item.quotationItemId(), item.purchaseTaskItemId(),
                item.quotedQuantity(), item.unitPrice(), item.deliveryTerms()))
            .toList();
        return new QuotationResult(result.quotationId(), result.supplierId(), result.quotedAt(),
            result.validUntil(), items);
    }
}
