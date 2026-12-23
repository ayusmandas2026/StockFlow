package com.stockflow.sales.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public record SalesOrderRequest(
        @NotBlank(message = "Sales order number is required")
        @Size(min = 2, max = 64, message = "Sales order number must be between 2 and 64 characters")
        String soNumber,

        @NotNull(message = "Customer ID is required")
        Long customerId,

        @NotNull(message = "Warehouse ID is required")
        Long warehouseId,

        @NotNull(message = "Order date is required")
        LocalDate orderDate,

        LocalDate expectedDeliveryDate,

        @Size(max = 1000, message = "Notes must not exceed 1000 characters")
        String notes,

        @NotEmpty(message = "At least one sales order item is required")
        List<@Valid SalesOrderItemRequest> items
) {
}
