package com.stockflow.supplier.dto;

import jakarta.validation.constraints.NotNull;

public record SupplierStatusRequest(
        @NotNull(message = "Active status is required")
        Boolean active
) {
}
