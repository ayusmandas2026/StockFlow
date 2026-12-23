package com.stockflow.transfer.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public record TransferActionRequest(
        @NotNull(message = "Action date is required")
        LocalDate actionDate,

        @Size(max = 500, message = "Notes must not exceed 500 characters")
        String notes,

        List<@Valid TransferActionItemRequest> items
) {
}
