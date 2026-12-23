package com.stockflow.procurement.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record PurchaseOrderItemRequest(
        @NotNull(message = "Product ID is required")
        Long productId,

        @NotNull(message = "Ordered quantity is required")
        @Min(value = 1, message = "Ordered quantity must be at least 1")
        Integer orderedQty,

        @NotNull(message = "Unit price is required")
        @DecimalMin(value = "0.0", inclusive = true, message = "Unit price cannot be negative")
        @Digits(integer = 15, fraction = 4, message = "Unit price must have at most 15 integer and 4 decimals")
        BigDecimal unitPrice,

        @DecimalMin(value = "0.0", inclusive = true, message = "Tax rate cannot be negative")
        @DecimalMax(value = "100.0", inclusive = true, message = "Tax rate cannot exceed 100")
        @Digits(integer = 3, fraction = 4, message = "Tax rate must have at most 3 integer and 4 decimals")
        BigDecimal taxRate
) {
}
