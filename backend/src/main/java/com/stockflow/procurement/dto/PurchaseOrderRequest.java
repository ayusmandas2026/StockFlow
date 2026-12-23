package com.stockflow.procurement.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public record PurchaseOrderRequest(
        @NotBlank(message = "PO number is required")
        @Size(min = 2, max = 64, message = "PO number must be between 2 and 64 characters")
        String poNumber,

        @NotNull(message = "Supplier ID is required")
        Long supplierId,

        @NotNull(message = "Warehouse ID is required")
        Long warehouseId,

        @NotNull(message = "Order date is required")
        LocalDate orderDate,

        LocalDate expectedDeliveryDate,

        @Size(max = 1000, message = "Notes must not exceed 1000 characters")
        String notes,

        @NotEmpty(message = "At least one purchase order item is required")
        List<@Valid PurchaseOrderItemRequest> items
) {
}
