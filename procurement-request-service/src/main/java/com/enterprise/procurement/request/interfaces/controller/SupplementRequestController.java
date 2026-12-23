package com.enterprise.procurement.request.interfaces.controller;

import com.enterprise.procurement.request.application.identity.CurrentUser;
import com.enterprise.procurement.request.application.service.SupplementApplicationService;
import com.enterprise.procurement.request.domain.enums.SupplementRequestStatus;
import com.enterprise.procurement.request.interfaces.dto.response.SupplementRequestStatusResult;
import com.enterprise.procurement.request.interfaces.response.ApiResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/supplement-requests")
public class SupplementRequestController {
    private final SupplementApplicationService applicationService;

    public SupplementRequestController(SupplementApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @PostMapping("/{id}/confirm")
    public ApiResponse<SupplementRequestStatusResult> confirm(@PathVariable Long id, CurrentUser currentUser) {
        SupplementRequestStatus status = applicationService.confirm(id, currentUser);
        return ApiResponse.success(new SupplementRequestStatusResult(id, status));
    }
}
