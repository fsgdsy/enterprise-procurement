package com.enterprise.procurement.request.interfaces.controller;

import com.enterprise.procurement.request.application.identity.CurrentUser;
import com.enterprise.procurement.request.application.service.ApprovalApplicationService;
import com.enterprise.procurement.request.application.service.ApprovalDecision;
import com.enterprise.procurement.request.application.service.ApprovalTodo;
import com.enterprise.procurement.request.application.service.PagedResult;
import com.enterprise.procurement.request.interfaces.dto.request.ApprovalDecisionRequest;
import com.enterprise.procurement.request.interfaces.dto.response.ApprovalDecisionResult;
import com.enterprise.procurement.request.interfaces.dto.response.ApprovalTodoResult;
import com.enterprise.procurement.request.interfaces.dto.response.PageResult;
import com.enterprise.procurement.request.interfaces.response.ApiResponse;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/approval-tasks")
public class ApprovalTaskController {
    private final ApprovalApplicationService applicationService;

    public ApprovalTaskController(ApprovalApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping
    public ApiResponse<PageResult<ApprovalTodoResult>> list(
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "10") int size,
        CurrentUser currentUser) {
        PagedResult<ApprovalTodo> result = applicationService.listTodo(currentUser, page, size);
        List<ApprovalTodoResult> items = result.items().stream()
            .map(ApprovalTaskController::toTodoResult).toList();
        return ApiResponse.success(new PageResult<>(items, result.total(), result.page(), result.size()));
    }

    @PostMapping("/{taskId}/approve")
    public ApiResponse<ApprovalDecisionResult> approve(
        @PathVariable Long taskId,
        @RequestBody(required = false) ApprovalDecisionRequest request,
        CurrentUser currentUser) {
        String comment = request == null ? null : request.comment();
        return ApiResponse.success(toDecisionResult(applicationService.approve(taskId, comment, currentUser)));
    }

    @PostMapping("/{taskId}/reject")
    public ApiResponse<ApprovalDecisionResult> reject(
        @PathVariable Long taskId,
        @RequestBody(required = false) ApprovalDecisionRequest request,
        CurrentUser currentUser) {
        String comment = request == null ? null : request.comment();
        return ApiResponse.success(toDecisionResult(applicationService.reject(taskId, comment, currentUser)));
    }

    private static ApprovalTodoResult toTodoResult(ApprovalTodo todo) {
        return new ApprovalTodoResult(todo.taskId(), todo.processInstanceId(), todo.purchaseRequestId(),
            todo.roundNo(), todo.nodeOrder(), todo.nodeCode(), todo.nodeName(), todo.approverId(),
            todo.approverName(), todo.activatedAt(), todo.requestNo(), todo.applicantId(),
            todo.applicantName(), todo.departmentId(), todo.departmentName(), todo.reason(),
            todo.requestStatus(), todo.submittedAt());
    }

    private static ApprovalDecisionResult toDecisionResult(ApprovalDecision decision) {
        return new ApprovalDecisionResult(decision.taskId(), decision.purchaseRequestId(),
            decision.taskStatus(), decision.requestStatus());
    }
}
