package com.stockflow.procurement.dto;

import java.math.BigDecimal;

public record GoodsReceiptItemResponse(
        Long id,
        Long productId,
        String productSku,
        String productName,
        int orderedQty,
        int previouslyReceivedQty,
        int newlyReceivedQty,
        BigDecimal unitPrice
) {
}
