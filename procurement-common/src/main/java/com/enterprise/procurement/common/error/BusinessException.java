package com.enterprise.procurement.common.error;

/** 携带统一错误码的业务异常，由公共异常处理类映射为 ApiResponse。 */
public class BusinessException extends RuntimeException {
    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
