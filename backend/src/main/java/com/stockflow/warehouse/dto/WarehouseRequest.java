package com.stockflow.warehouse.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record WarehouseRequest(
        @NotBlank(message = "Warehouse code is required")
        @Size(min = 2, max = 50, message = "Warehouse code must be between 2 and 50 characters")
        String code,

        @NotBlank(message = "Warehouse name is required")
        @Size(min = 2, max = 150, message = "Warehouse name must be between 2 and 150 characters")
        String name,

        @Size(max = 255, message = "Address must not exceed 255 characters")
        String address,

        @Size(max = 100, message = "City must not exceed 100 characters")
        String city,

        @Size(max = 100, message = "State must not exceed 100 characters")
        String state,

        @Size(max = 30, message = "Postal code must not exceed 30 characters")
        String postalCode,

        Boolean active
) {
}
