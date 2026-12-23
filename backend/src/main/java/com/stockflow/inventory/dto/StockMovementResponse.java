package com.stockflow.inventory.dto;

import com.stockflow.inventory.entity.MovementType;
import java.time.Instant;

public record StockMovementResponse(
        Long id,
        Long productId,
        String productSku,
        String productName,
        Long warehouseId,
        String warehouseCode,
        String warehouseName,
        MovementType movementType,
        int quantity,
        int previousOnHandQty,
        int newOnHandQty,
        String reason,
        String referenceNumber,
        String idempotencyKey,
        Long performedByUserId,
        String performedByEmail,
        Instant createdAt
) {
}
