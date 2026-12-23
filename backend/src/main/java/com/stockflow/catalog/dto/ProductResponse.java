package com.stockflow.catalog.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record ProductResponse(
        Long id,
        String sku,
        String name,
        String description,
        Long categoryId,
        String categoryName,
        String unitOfMeasure,
        BigDecimal costPrice,
        BigDecimal sellingPrice,
        int reorderLevel,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
