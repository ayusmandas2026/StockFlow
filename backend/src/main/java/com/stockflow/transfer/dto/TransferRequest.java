package com.stockflow.transfer.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public record TransferRequest(
        @NotBlank(message = "Transfer number is required")
        @Size(min = 2, max = 64, message = "Transfer number must be between 2 and 64 characters")
        String transferNumber,

        @NotNull(message = "Source warehouse ID is required")
        Long sourceWarehouseId,

        @NotNull(message = "Destination warehouse ID is required")
        Long destinationWarehouseId,

        @NotNull(message = "Transfer date is required")
        LocalDate transferDate,

        LocalDate expectedArrivalDate,

        @Size(max = 1000, message = "Notes must not exceed 1000 characters")
        String notes,

        @NotEmpty(message = "At least one transfer item is required")
        List<@Valid TransferItemRequest> items
) {
}
