package com.stockflow.supplier.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SupplierRequest(
        @NotBlank(message = "Supplier code is required")
        @Size(min = 2, max = 50, message = "Supplier code must be between 2 and 50 characters")
        String code,

        @NotBlank(message = "Company name is required")
        @Size(min = 2, max = 200, message = "Company name must be between 2 and 200 characters")
        String companyName,

        @Size(max = 150, message = "Contact person must not exceed 150 characters")
        String contactPerson,

        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        @Size(max = 255, message = "Email must not exceed 255 characters")
        String email,

        @Size(max = 50, message = "Phone number must not exceed 50 characters")
        String phone,

        @Size(max = 255, message = "Address must not exceed 255 characters")
        String address,

        @Size(max = 100, message = "City must not exceed 100 characters")
        String city,

        @Size(max = 100, message = "State must not exceed 100 characters")
        String state,

        @Size(max = 100, message = "Country must not exceed 100 characters")
        String country,

        @Size(max = 30, message = "Postal code must not exceed 30 characters")
        String postalCode,

        @Size(max = 30, message = "GSTIN must not exceed 30 characters")
        String gstin,

        @Size(max = 150, message = "Payment terms must not exceed 150 characters")
        String paymentTerms,

        Boolean active
) {
}
