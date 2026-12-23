package com.stockflow.sales.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public record FulfilOrderRequest(
        @NotNull(message = "Fulfilment date is required")
        LocalDate fulfilmentDate,

        @Size(max = 100, message = "Idempotency key must not exceed 100 characters")
        String idempotencyKey,

        @Size(max = 500, message = "Notes must not exceed 500 characters")
        String notes,

        @NotEmpty(message = "At least one fulfilment item is required")
        List<@Valid FulfilOrderItemRequest> items
) {
}
