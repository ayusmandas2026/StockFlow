package com.stockflow.inventory.dto;

import java.time.Instant;

public record InventoryBalanceResponse(
        Long id,
        Long productId,
        String productSku,
        String productName,
        Long warehouseId,
        String warehouseCode,
        String warehouseName,
        int onHandQty,
        int reservedQty,
        int availableQty,
        int reorderLevel,
        boolean lowStock,
        Instant updatedAt
) {
}
