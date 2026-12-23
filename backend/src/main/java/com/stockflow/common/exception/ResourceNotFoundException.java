package com.stockflow.common.exception;

import org.springframework.http.HttpStatus;

public class ResourceNotFoundException extends StockFlowException {

    public ResourceNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, ErrorCode.RESOURCE_NOT_FOUND, message);
    }

    public ResourceNotFoundException(String resourceName, Object identifier) {
        super(
                HttpStatus.NOT_FOUND,
                ErrorCode.RESOURCE_NOT_FOUND,
                resourceName + " not found with identifier: " + identifier
        );
    }
}
