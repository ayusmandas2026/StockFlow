package com.stockflow.transfer.dto;

public record TransferItemResponse(
        Long id,
        Long productId,
        String productSku,
        String productName,
        int requestedQty,
        int dispatchedQty,
        int receivedQty,
        int inTransitQty,
        int remainingToDispatchQty
) {
}
