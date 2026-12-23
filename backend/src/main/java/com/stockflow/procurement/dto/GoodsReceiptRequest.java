package com.stockflow.procurement.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public record GoodsReceiptRequest(
        @NotBlank(message = "Receipt number is required")
        @Size(min = 2, max = 64, message = "Receipt number must be between 2 and 64 characters")
        String receiptNumber,

        @NotNull(message = "Purchase order ID is required")
        Long purchaseOrderId,

        @NotNull(message = "Received date is required")
        LocalDate receivedDate,

        @Size(max = 150, message = "Supplier delivery reference must not exceed 150 characters")
        String supplierDeliveryReference,

        @Size(max = 100, message = "Idempotency key must not exceed 100 characters")
        String idempotencyKey,

        @Size(max = 1000, message = "Notes must not exceed 1000 characters")
        String notes,

        @NotEmpty(message = "At least one goods receipt item is required")
        List<@Valid GoodsReceiptItemRequest> items
) {
}
