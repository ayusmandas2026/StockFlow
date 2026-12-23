package com.stockflow.warehouse.dto;

import jakarta.validation.constraints.NotNull;

public record WarehouseStatusRequest(
        @NotNull(message = "Active status is required")
        Boolean active
) {
}
