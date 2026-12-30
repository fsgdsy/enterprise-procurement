package com.enterprise.procurement.purchase.interfaces.advice;

import com.enterprise.procurement.common.api.ApiResponse;
import com.enterprise.procurement.purchase.application.service.OrderCreationRejectedException;
import com.enterprise.procurement.purchase.application.service.PurchaseOrderNotFoundException;
import com.enterprise.procurement.purchase.application.service.PurchaseTaskNotFoundException;
import com.enterprise.procurement.purchase.application.service.ReceiptRecordNotFoundException;
import com.enterprise.procurement.purchase.interfaces.dto.response.OrderCreationFailureResult;
import com.enterprise.procurement.request.api.SupplementRequirementRejectedException;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** 采购模块接口层的异常到统一响应的映射。 */
@Slf4j
@RestControllerAdvice
public class PurchaseExceptionHandler {

    /** 请求参数或业务校验不合法时返回 400。 */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Void>> invalidArgument(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(ApiResponse.error("INVALID_ARGUMENT", exception.getMessage()));
    }

    /** 采购任务不存在时返回 404。 */
    @ExceptionHandler(PurchaseTaskNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> taskNotFound(PurchaseTaskNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse.error("PROCUREMENT_TASK_NOT_FOUND", exception.getMessage()));
    }

    /** 采购订单不存在时返回 404。 */
    @ExceptionHandler(PurchaseOrderNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> orderNotFound(PurchaseOrderNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse.error("PROCUREMENT_ORDER_NOT_FOUND", exception.getMessage()));
    }

    /** 收货记录不存在时返回 404。 */
    @ExceptionHandler(ReceiptRecordNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> receiptNotFound(ReceiptRecordNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse.error("RECEIPT_RECORD_NOT_FOUND", exception.getMessage()));
    }

    /** 创建订单因报价失效被拒绝时返回 409 并携带全部失效选择明细。 */
    @ExceptionHandler(OrderCreationRejectedException.class)
    public ResponseEntity<ApiResponse<OrderCreationFailureResult>> orderCreationRejected(
        OrderCreationRejectedException exception) {
        List<OrderCreationFailureResult.InvalidSelectionResult> invalidSelections = exception.invalidSelections()
            .stream()
            .map(selection -> new OrderCreationFailureResult.InvalidSelectionResult(
                selection.purchaseTaskItemId(), selection.itemName(), selection.quotationItemId(),
                selection.supplierId(), selection.supplierName(), selection.qualificationStatus(),
                selection.cooperationStatus(), selection.reason()))
            .toList();
        OrderCreationFailureResult result = new OrderCreationFailureResult(exception.taskId(), invalidSelections);
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(new ApiResponse<>("STATE_CONFLICT", exception.getMessage(), result));
    }

    /** 需求模块拒绝补充要求时返回 409，并提示刷新后重试。 */
    @ExceptionHandler(SupplementRequirementRejectedException.class)
    public ResponseEntity<ApiResponse<Void>> supplementRejected(SupplementRequirementRejectedException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(ApiResponse.error("STATE_CONFLICT", exception.getMessage()));
    }

    /** 数据库唯一约束冲突时返回 409，提示刷新后重试。 */
    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<ApiResponse<Void>> duplicateKey(DuplicateKeyException exception) {
        log.warn("采购模块唯一约束冲突", exception);
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(ApiResponse.error("STATE_CONFLICT", "任务状态已变化或订单已存在，请刷新后重试"));
    }

    /** 未预期异常统一记录日志并返回 500。 */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> unexpected(Exception exception) {
        log.error("Unhandled purchase exception", exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ApiResponse.error("INTERNAL_ERROR", "服务处理请求时发生异常"));
    }
}
