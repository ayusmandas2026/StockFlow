package com.stockflow.supplier.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record SupplierProductResponse(
        Long id,
        Long supplierId,
        String supplierCode,
        Long productId,
        String productSku,
        String productName,
        String supplierProductCode,
        BigDecimal unitPurchasePrice,
        int minOrderQty,
        int leadTimeDays,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
