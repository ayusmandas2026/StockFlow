package com.stockflow.sales.dto;

import jakarta.validation.constraints.NotNull;

public record CustomerStatusRequest(
        @NotNull(message = "Active status is required")
        Boolean active
) {
}
