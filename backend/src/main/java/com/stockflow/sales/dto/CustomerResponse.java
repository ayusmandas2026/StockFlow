package com.stockflow.sales.dto;

import com.stockflow.sales.entity.CustomerType;
import java.time.Instant;

public record CustomerResponse(
        Long id,
        String code,
        String name,
        CustomerType customerType,
        String email,
        String phone,
        String billingAddress,
        String shippingAddress,
        String city,
        String state,
        String country,
        String postalCode,
        String gstin,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
