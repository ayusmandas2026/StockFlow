package com.stockflow.transfer.dto;

import jakarta.validation.constraints.Size;

public record CancelTransferRequest(
        @Size(max = 500, message = "Cancellation reason must not exceed 500 characters")
        String reason
) {
}
