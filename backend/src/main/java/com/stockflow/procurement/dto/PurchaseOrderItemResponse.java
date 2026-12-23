package com.stockflow.procurement.dto;

import java.math.BigDecimal;

public record PurchaseOrderItemResponse(
        Long id,
        Long productId,
        String productSku,
        String productName,
        int orderedQty,
        int receivedQty,
        int outstandingQty,
        BigDecimal unitPrice,
        BigDecimal taxRate,
        BigDecimal lineTotal
) {
}
