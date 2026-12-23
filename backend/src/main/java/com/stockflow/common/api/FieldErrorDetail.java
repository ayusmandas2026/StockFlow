package com.stockflow.common.api;

public record FieldErrorDetail(
        String field,
        String message,
        Object rejectedValue
) {
}
