package com.stockflow.catalog.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record ProductRequest(
        @NotBlank(message = "SKU is required")
        @Size(min = 2, max = 64, message = "SKU must be between 2 and 64 characters")
        String sku,

        @NotBlank(message = "Product name is required")
        @Size(min = 2, max = 200, message = "Product name must be between 2 and 200 characters")
        String name,

        @Size(max = 1000, message = "Description must not exceed 1000 characters")
        String description,

        @NotNull(message = "Category ID is required")
        Long categoryId,

        @NotBlank(message = "Unit of measure is required")
        @Size(max = 30, message = "Unit of measure must not exceed 30 characters")
        String unitOfMeasure,

        @NotNull(message = "Cost price is required")
        @DecimalMin(value = "0.0", inclusive = true, message = "Cost price cannot be negative")
        @Digits(integer = 15, fraction = 4, message = "Cost price must have at most 15 integer and 4 decimal digits")
        BigDecimal costPrice,

        @NotNull(message = "Selling price is required")
        @DecimalMin(value = "0.0", inclusive = true, message = "Selling price cannot be negative")
        @Digits(integer = 15, fraction = 4, message = "Selling price must have at most 15 integer and 4 decimal digits")
        BigDecimal sellingPrice,

        @NotNull(message = "Reorder level is required")
        @Min(value = 0, message = "Reorder level cannot be negative")
        Integer reorderLevel,

        Boolean active
) {
}
