package com.enterprise.procurement.purchase.interfaces.controller;

import com.enterprise.procurement.common.api.ApiResponse;
import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.purchase.application.service.QuotationOptionsQueryResult;
import com.enterprise.procurement.purchase.application.service.QuotationOptionsQueryService;
import com.enterprise.procurement.purchase.interfaces.dto.response.QuotationOptionsResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 采购任务报价选项查询接口。 */
@RestController
@RequestMapping("/api/procurement-tasks/{taskId}/quotation-options")
@RequiredArgsConstructor
public class QuotationOptionsController {
    private final QuotationOptionsQueryService quotationOptionsQueryService;

    /** 查询任务内全部任务项及每个任务项的报价候选。 */
    @GetMapping
    public ApiResponse<QuotationOptionsResult> query(@PathVariable Long taskId, CurrentUser currentUser) {
        QuotationOptionsQueryResult result = quotationOptionsQueryService.query(taskId, currentUser);
        return ApiResponse.success(toResult(result));
    }

    /** 把应用层查询结果转换成对外响应。 */
    private static QuotationOptionsResult toResult(QuotationOptionsQueryResult result) {
        List<QuotationOptionsResult.ItemOptionsResult> items = result.items().stream()
            .map(item -> new QuotationOptionsResult.ItemOptionsResult(item.purchaseTaskItemId(), item.itemName(),
                item.specification(), item.quantity(), item.unit(), item.quotationOptions().stream()
                    .map(option -> new QuotationOptionsResult.QuotationOptionResult(option.quotationId(),
                        option.quotationItemId(), option.supplierId(), option.quotedQuantity(), option.unitPrice(),
                        option.deliveryTerms()))
                    .toList()))
            .toList();
        return new QuotationOptionsResult(result.taskId(), result.status(), items);
    }
}
