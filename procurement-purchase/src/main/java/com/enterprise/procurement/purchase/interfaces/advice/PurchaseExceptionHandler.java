package com.enterprise.procurement.purchase.interfaces.advice;

import com.enterprise.procurement.common.api.ApiResponse;
import com.enterprise.procurement.purchase.application.service.QuotationTaskNotFoundException;
import lombok.extern.slf4j.Slf4j;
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
    @ExceptionHandler(QuotationTaskNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> taskNotFound(QuotationTaskNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse.error("PROCUREMENT_TASK_NOT_FOUND", exception.getMessage()));
    }

    /** 未预期异常统一记录日志并返回 500。 */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> unexpected(Exception exception) {
        log.error("Unhandled purchase exception", exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ApiResponse.error("INTERNAL_ERROR", "服务处理请求时发生异常"));
    }
}
