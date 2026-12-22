package com.enterprise.procurement.request.interfaces.controller;

import com.enterprise.procurement.request.application.identity.CurrentUser;
import com.enterprise.procurement.request.application.service.PurchaseRequestApplicationService;
import com.enterprise.procurement.request.application.service.PurchaseRequestCreated;
import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;
import com.enterprise.procurement.request.interfaces.dto.request.PurchaseRequestContentDto;
import com.enterprise.procurement.request.interfaces.dto.response.PurchaseRequestResult;
import com.enterprise.procurement.request.interfaces.dto.response.PurchaseRequestStatusResult;
import com.enterprise.procurement.request.interfaces.response.ApiResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/purchase-requests")
public class PurchaseRequestController {
    private final PurchaseRequestApplicationService applicationService;

    public PurchaseRequestController(PurchaseRequestApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @PostMapping
    public ApiResponse<PurchaseRequestResult> create(@RequestBody PurchaseRequestContentDto request,
                                                     CurrentUser currentUser) {
        PurchaseRequestCreated created = applicationService.create(
            request.reason(), request.toDomainItems(), currentUser);
        return ApiResponse.success(new PurchaseRequestResult(created.id(), created.requestNo(), created.status()));
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> replace(@PathVariable Long id, @RequestBody PurchaseRequestContentDto request,
                                     CurrentUser currentUser) {
        applicationService.replace(id, request.reason(), request.toDomainItems(), currentUser);
        return ApiResponse.success(null);
    }

    @PostMapping("/{id}/submit")
    public ApiResponse<PurchaseRequestStatusResult> submit(@PathVariable Long id, CurrentUser currentUser) {
        PurchaseRequestStatus status = applicationService.submit(id, currentUser);
        return ApiResponse.success(new PurchaseRequestStatusResult(id, status));
    }
}
