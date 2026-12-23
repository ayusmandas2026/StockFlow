package com.stockflow.sales.dto;

import com.stockflow.sales.entity.SalesOrderStatus;
import java.time.Instant;

public record SalesOrderHistoryResponse(
        Long id,
        Long salesOrderId,
        SalesOrderStatus fromStatus,
        SalesOrderStatus toStatus,
        String action,
        String notes,
        Long performedByUserId,
        String performedByEmail,
        Instant createdAt
) {
}
