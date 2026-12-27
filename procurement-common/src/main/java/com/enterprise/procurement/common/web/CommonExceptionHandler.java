package com.enterprise.procurement.common.web;

import com.enterprise.procurement.common.api.ApiResponse;
import com.enterprise.procurement.common.error.BusinessException;
import com.enterprise.procurement.common.error.ErrorCode;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** 处理实现统一错误码的业务异常；各模块自身的异常映射仍由模块内拦截器负责。 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CommonExceptionHandler {
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> businessException(BusinessException exception) {
        ErrorCode errorCode = exception.getErrorCode();
        return ResponseEntity.status(errorCode.httpStatus())
            .body(ApiResponse.error(errorCode.code(), exception.getMessage()));
    }
}
