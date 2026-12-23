package com.stockflow.warehouse.dto;

import java.time.Instant;

public record WarehouseResponse(
        Long id,
        String code,
        String name,
        String address,
        String city,
        String state,
        String postalCode,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
