package com.stockflow.sales.dto;

import com.stockflow.sales.entity.SalesOrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record SalesOrderResponse(
        Long id,
        String soNumber,
        Long customerId,
        String customerCode,
        String customerName,
        Long warehouseId,
        String warehouseCode,
        String warehouseName,
        LocalDate orderDate,
        LocalDate expectedDeliveryDate,
        SalesOrderStatus status,
        BigDecimal subtotal,
        BigDecimal discountAmount,
        BigDecimal taxAmount,
        BigDecimal totalAmount,
        String notes,
        String cancellationReason,
        Long createdByUserId,
        String createdByEmail,
        Long confirmedByUserId,
        String confirmedByEmail,
        Instant confirmedAt,
        Long fulfilledByUserId,
        String fulfilledByEmail,
        Instant fulfilledAt,
        List<SalesOrderItemResponse> items,
        Instant createdAt,
        Instant updatedAt
) {
}
