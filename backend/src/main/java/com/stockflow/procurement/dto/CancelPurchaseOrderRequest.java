package com.stockflow.procurement.dto;

import jakarta.validation.constraints.Size;

public record CancelPurchaseOrderRequest(
        @Size(max = 500, message = "Cancellation reason must not exceed 500 characters")
        String reason
) {
}
