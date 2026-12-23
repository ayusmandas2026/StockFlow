package com.stockflow.sales.dto;

import java.math.BigDecimal;

public record SalesOrderItemResponse(
        Long id,
        Long productId,
        String productSku,
        String productName,
        int orderedQty,
        int reservedQty,
        int fulfilledQty,
        int remainingToFulfilQty,
        BigDecimal unitSellingPrice,
        BigDecimal discountAmount,
        BigDecimal taxRate,
        BigDecimal lineTotal
) {
}
