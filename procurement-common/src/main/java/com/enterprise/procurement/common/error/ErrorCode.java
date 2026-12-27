package com.enterprise.procurement.common.error;

import org.springframework.http.HttpStatus;

/** 统一的业务错误码及其对应的 HTTP 状态。 */
public record ErrorCode(String code, HttpStatus httpStatus) {
    public static final ErrorCode INVALID_ARGUMENT = new ErrorCode("INVALID_ARGUMENT", HttpStatus.BAD_REQUEST);
    public static final ErrorCode UNAUTHENTICATED = new ErrorCode("UNAUTHENTICATED", HttpStatus.UNAUTHORIZED);
    public static final ErrorCode FORBIDDEN = new ErrorCode("FORBIDDEN", HttpStatus.FORBIDDEN);
    public static final ErrorCode STATE_CONFLICT = new ErrorCode("STATE_CONFLICT", HttpStatus.CONFLICT);
    public static final ErrorCode INTERNAL_ERROR = new ErrorCode("INTERNAL_ERROR", HttpStatus.INTERNAL_SERVER_ERROR);
}
