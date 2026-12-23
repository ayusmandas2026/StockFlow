package com.stockflow.common.exception;

import org.springframework.http.HttpStatus;

public class UnauthorizedException extends StockFlowException {

    public UnauthorizedException(String message) {
        super(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED, message);
    }
}
