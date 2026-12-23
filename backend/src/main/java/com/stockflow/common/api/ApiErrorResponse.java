package com.stockflow.common.api;

import java.time.Instant;
import java.util.List;

public record ApiErrorResponse(
        boolean success,
        int status,
        String errorCode,
        String message,
        String path,
        List<FieldErrorDetail> fieldErrors,
        Instant timestamp
) {

    public static ApiErrorResponse of(int status, String errorCode, String message, String path) {
        return new ApiErrorResponse(false, status, errorCode, message, path, null, Instant.now());
    }

    public static ApiErrorResponse ofValidation(
            int status,
            String errorCode,
            String message,
            String path,
            List<FieldErrorDetail> fieldErrors
    ) {
        return new ApiErrorResponse(false, status, errorCode, message, path, fieldErrors, Instant.now());
    }
}
