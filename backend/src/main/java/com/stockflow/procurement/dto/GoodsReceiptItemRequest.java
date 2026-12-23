package com.stockflow.procurement.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record GoodsReceiptItemRequest(
        @NotNull(message = "Product ID is required")
        Long productId,

        @NotNull(message = "Received quantity is required")
        @Min(value = 1, message = "Received quantity must be at least 1")
        Integer receivedQty
) {
}
