package com.enterprise.procurement.request.interfaces.advice;

import com.enterprise.procurement.request.application.identity.UnauthenticatedException;
import com.enterprise.procurement.request.application.service.ApprovalTaskNotFoundException;
import com.enterprise.procurement.request.application.service.ForbiddenException;
import com.enterprise.procurement.request.application.service.SupplementRequestNotFoundException;
import com.enterprise.procurement.request.interfaces.response.ApiResponse;
import com.enterprise.procurement.request.infrastructure.persistence.RequestNotFoundException;
import com.enterprise.procurement.request.infrastructure.persistence.RequestWriteConflictException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Void>> invalidArgument(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(ApiResponse.error("INVALID_ARGUMENT", exception.getMessage()));
    }

    @ExceptionHandler(UnauthenticatedException.class)
    public ResponseEntity<ApiResponse<Void>> unauthenticated(UnauthenticatedException exception) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
            .body(ApiResponse.error("UNAUTHENTICATED", exception.getMessage()));
    }

    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<ApiResponse<Void>> forbidden(ForbiddenException exception) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
            .body(ApiResponse.error("FORBIDDEN", exception.getMessage()));
    }

    @ExceptionHandler(RequestNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> notFound(RequestNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse.error("REQUEST_NOT_FOUND", exception.getMessage()));
    }

    @ExceptionHandler(ApprovalTaskNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> taskNotFound(ApprovalTaskNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse.error("TASK_NOT_FOUND", exception.getMessage()));
    }

    @ExceptionHandler(SupplementRequestNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> supplementNotFound(SupplementRequestNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse.error("SUPPLEMENT_NOT_FOUND", exception.getMessage()));
    }

    @ExceptionHandler({RequestWriteConflictException.class, IllegalStateException.class})
    public ResponseEntity<ApiResponse<Void>> conflict(RuntimeException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(ApiResponse.error("STATE_CONFLICT", exception.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> unexpected(Exception exception) {
        log.error("Unhandled request exception", exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ApiResponse.error("INTERNAL_ERROR", "服务处理请求时发生异常"));
    }
}