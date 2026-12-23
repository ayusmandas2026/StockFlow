package com.stockflow.common.exception;

import org.springframework.http.HttpStatus;

public class ConflictException extends StockFlowException {

    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, ErrorCode.CONFLICT, message);
    }
}
