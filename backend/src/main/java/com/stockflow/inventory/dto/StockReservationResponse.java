package com.stockflow.inventory.dto;

import com.stockflow.inventory.entity.StockReservationStatus;
import java.time.Instant;

public record StockReservationResponse(
        Long id,
        Long salesOrderId,
        String salesOrderNumber,
        Long salesOrderItemId,
        Long productId,
        String productSku,
        String productName,
        Long warehouseId,
        String warehouseCode,
        int reservedQty,
        int fulfilledQty,
        int outstandingQty,
        StockReservationStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}
