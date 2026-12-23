package com.stockflow.common.exception;

import org.springframework.http.HttpStatus;

public class ForbiddenException extends StockFlowException {

    public ForbiddenException(String message) {
        super(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, message);
    }
}
