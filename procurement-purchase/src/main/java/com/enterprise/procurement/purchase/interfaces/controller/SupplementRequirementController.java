package com.enterprise.procurement.purchase.interfaces.controller;

import com.enterprise.procurement.common.api.ApiResponse;
import com.enterprise.procurement.identity.api.CurrentUser;
import com.enterprise.procurement.purchase.application.service.SupplementRequirementService;
import com.enterprise.procurement.purchase.domain.enums.PurchaseTaskStatus;
import com.enterprise.procurement.purchase.interfaces.dto.request.SupplementRequirementRequestDto;
import com.enterprise.procurement.purchase.interfaces.dto.response.SupplementRequirementResult;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 采购任务补充要求接口，供采购人员提交整笔申请的缺失信息。 */
@RestController
@RequestMapping("/api/procurement-tasks/{taskId}/supplement-requests")
@RequiredArgsConstructor
public class SupplementRequirementController {
    private final SupplementRequirementService supplementRequirementService;

    /** 提交补充要求并将采购任务置为等待补充状态。 */
    @PostMapping
    public ApiResponse<SupplementRequirementResult> submit(@PathVariable Long taskId,
                                                           @RequestBody SupplementRequirementRequestDto request,
                                                           CurrentUser currentUser) {
        supplementRequirementService.submit(taskId, request.reason(), request.toMissingItems(), currentUser);
        return ApiResponse.success(new SupplementRequirementResult(
            taskId, PurchaseTaskStatus.SUPPLEMENT_REQUIRED.name()));
    }
}
