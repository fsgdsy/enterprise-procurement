package com.enterprise.procurement.request.interfaces.controller;

import com.enterprise.procurement.request.application.identity.CurrentUser;
import com.enterprise.procurement.request.application.service.PagedResult;
import com.enterprise.procurement.request.application.service.PurchaseRequestApplicationService;
import com.enterprise.procurement.request.application.service.PurchaseRequestCreated;
import com.enterprise.procurement.request.application.service.PurchaseRequestDetail;
import com.enterprise.procurement.request.application.service.PurchaseRequestSummary;
import com.enterprise.procurement.request.domain.enums.PurchaseRequestStatus;
import com.enterprise.procurement.request.domain.model.ApprovalProcessInstance;
import com.enterprise.procurement.request.domain.model.ApprovalTask;
import com.enterprise.procurement.request.domain.model.PurchaseRequestItem;
import com.enterprise.procurement.request.domain.model.SupplementRequest;
import com.enterprise.procurement.request.interfaces.dto.request.PurchaseRequestContentDto;
import com.enterprise.procurement.request.interfaces.dto.response.PageResult;
import com.enterprise.procurement.request.interfaces.dto.response.PurchaseRequestDetailResult;
import com.enterprise.procurement.request.interfaces.dto.response.PurchaseRequestResult;
import com.enterprise.procurement.request.interfaces.dto.response.PurchaseRequestStatusResult;
import com.enterprise.procurement.request.interfaces.dto.response.PurchaseRequestSummaryResult;
import com.enterprise.procurement.request.interfaces.response.ApiResponse;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/api/purchase-requests")
public class PurchaseRequestController {
    private final PurchaseRequestApplicationService applicationService;
    private final JsonMapper json;

    public PurchaseRequestController(PurchaseRequestApplicationService applicationService, JsonMapper json) {
        this.applicationService = applicationService;
        this.json = json;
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

    @GetMapping
    public ApiResponse<PageResult<PurchaseRequestSummaryResult>> list(
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "10") int size,
        CurrentUser currentUser) {
        PagedResult<PurchaseRequestSummary> result = applicationService.list(currentUser, status, page, size);
        List<PurchaseRequestSummaryResult> items = result.items().stream()
            .map(item -> new PurchaseRequestSummaryResult(item.id(), item.requestNo(), item.reason(),
                item.status(), item.submittedAt(), item.createdAt()))
            .toList();
        return ApiResponse.success(new PageResult<>(items, result.total(), result.page(), result.size()));
    }

    @GetMapping("/{id}")
    public ApiResponse<PurchaseRequestDetailResult> detail(@PathVariable Long id, CurrentUser currentUser) {
        return ApiResponse.success(toDetailResult(applicationService.detail(id, currentUser)));
    }

    private PurchaseRequestDetailResult toDetailResult(PurchaseRequestDetail detail) {
        List<PurchaseRequestDetailResult.ItemResult> items = detail.items().stream()
            .map(this::toItemResult).toList();
        List<PurchaseRequestDetailResult.ApprovalRecordResult> records = detail.approvalRecords().stream()
            .map(record -> new PurchaseRequestDetailResult.ApprovalRecordResult(
                record.id(), record.approvalTaskId(), record.nodeOrder(), record.nodeCode(), record.nodeName(),
                record.approverId(), record.approverName(), record.result(), record.comment(), record.approvedAt()))
            .toList();
        List<PurchaseRequestDetailResult.SupplementRequestResult> supplements = detail.supplementRequests().stream()
            .map(this::toSupplementResult).toList();
        return new PurchaseRequestDetailResult(detail.id(), detail.requestNo(), detail.applicantId(),
            detail.applicantName(), detail.departmentId(), detail.departmentName(), detail.reason(),
            detail.status(), detail.submittedAt(), items, records, supplements,
            toProgressResult(detail.latestApproval()));
    }

    private PurchaseRequestDetailResult.ItemResult toItemResult(PurchaseRequestItem item) {
        return new PurchaseRequestDetailResult.ItemResult(item.itemName(), item.specification(),
            item.quantity(), item.unit());
    }

    private PurchaseRequestDetailResult.SupplementRequestResult toSupplementResult(SupplementRequest supplement) {
        Object missingItems = json.readValue(supplement.missingItems(), Object.class);
        return new PurchaseRequestDetailResult.SupplementRequestResult(supplement.id(),
            supplement.procurementTaskId(), supplement.reason(), missingItems, supplement.status(),
            supplement.completedAt());
    }

    private PurchaseRequestDetailResult.ApprovalProgressResult toProgressResult(
        ApprovalProcessInstance process) {
        if (process == null) {
            return null;
        }
        List<PurchaseRequestDetailResult.TaskResult> tasks = process.tasks().stream()
            .map(this::toTaskResult).toList();
        return new PurchaseRequestDetailResult.ApprovalProgressResult(process.id(), process.roundNo(),
            process.status(), process.startedAt(), process.endedAt(), tasks);
    }

    private PurchaseRequestDetailResult.TaskResult toTaskResult(ApprovalTask task) {
        return new PurchaseRequestDetailResult.TaskResult(task.id(), task.nodeOrder(), task.nodeCode(),
            task.nodeName(), task.approverId(), task.approverName(), task.status(), task.activatedAt(),
            task.completedAt());
    }
}
