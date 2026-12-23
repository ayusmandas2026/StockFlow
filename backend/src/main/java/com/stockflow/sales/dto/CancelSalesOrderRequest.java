package com.stockflow.sales.dto;

import jakarta.validation.constraints.Size;

public record CancelSalesOrderRequest(
        @Size(max = 500, message = "Cancellation reason must not exceed 500 characters")
        String reason
) {
}
