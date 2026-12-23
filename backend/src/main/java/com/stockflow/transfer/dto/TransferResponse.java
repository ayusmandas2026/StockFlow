package com.stockflow.transfer.dto;

import com.stockflow.transfer.entity.TransferStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record TransferResponse(
        Long id,
        String transferNumber,
        Long sourceWarehouseId,
        String sourceWarehouseCode,
        String sourceWarehouseName,
        Long destinationWarehouseId,
        String destinationWarehouseCode,
        String destinationWarehouseName,
        TransferStatus status,
        Long requestedByUserId,
        String requestedByEmail,
        Long approvedByUserId,
        String approvedByEmail,
        Long dispatchedByUserId,
        String dispatchedByEmail,
        Long receivedByUserId,
        String receivedByEmail,
        LocalDate transferDate,
        LocalDate expectedArrivalDate,
        LocalDate dispatchDate,
        LocalDate receiptDate,
        String notes,
        String cancellationReason,
        List<TransferItemResponse> items,
        Instant createdAt,
        Instant updatedAt
) {
}
