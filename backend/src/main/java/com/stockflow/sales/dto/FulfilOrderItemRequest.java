package com.stockflow.sales.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record FulfilOrderItemRequest(
        @NotNull(message = "Product ID is required")
        Long productId,

        @NotNull(message = "Fulfilment quantity is required")
        @Min(value = 1, message = "Fulfilment quantity must be at least 1")
        Integer quantity
) {
}
