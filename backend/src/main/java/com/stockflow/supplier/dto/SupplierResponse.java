package com.stockflow.supplier.dto;

import java.time.Instant;

public record SupplierResponse(
        Long id,
        String code,
        String companyName,
        String contactPerson,
        String email,
        String phone,
        String address,
        String city,
        String state,
        String country,
        String postalCode,
        String gstin,
        String paymentTerms,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
