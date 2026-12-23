package com.stockflow.supplier.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record SupplierProductRequest(
        @NotNull(message = "Product ID is required")
        Long productId,

        @Size(max = 100, message = "Supplier product code must not exceed 100 characters")
        String supplierProductCode,

        @NotNull(message = "Unit purchase price is required")
        @DecimalMin(value = "0.0", inclusive = true, message = "Unit purchase price cannot be negative")
        @Digits(integer = 15, fraction = 4, message = "Unit purchase price must have at most 15 integer and 4 decimals")
        BigDecimal unitPurchasePrice,

        @NotNull(message = "Minimum order quantity is required")
        @Min(value = 1, message = "Minimum order quantity must be at least 1")
        Integer minOrderQty,

        @NotNull(message = "Lead time days is required")
        @Min(value = 0, message = "Lead time days cannot be negative")
        Integer leadTimeDays,

        Boolean active
) {
}
