package com.stockflow.procurement.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record GoodsReceiptResponse(
        Long id,
        String receiptNumber,
        Long purchaseOrderId,
        String poNumber,
        Long warehouseId,
        String warehouseCode,
        LocalDate receivedDate,
        Long receivedByUserId,
        String receivedByEmail,
        String supplierDeliveryReference,
        String idempotencyKey,
        String notes,
        List<GoodsReceiptItemResponse> items,
        Instant createdAt
) {
}
