package com.stockflow.transfer.dto;

import com.stockflow.transfer.entity.TransferStatus;
import java.time.Instant;

public record TransferHistoryResponse(
        Long id,
        Long transferId,
        TransferStatus fromStatus,
        TransferStatus toStatus,
        String action,
        String notes,
        Long performedByUserId,
        String performedByEmail,
        Instant createdAt
) {
}
