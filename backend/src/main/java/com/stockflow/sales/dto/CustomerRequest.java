package com.stockflow.sales.dto;

import com.stockflow.sales.entity.CustomerType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CustomerRequest(
        @NotBlank(message = "Customer code is required")
        @Size(min = 2, max = 50, message = "Customer code must be between 2 and 50 characters")
        String code,

        @NotBlank(message = "Customer name is required")
        @Size(min = 2, max = 200, message = "Customer name must be between 2 and 200 characters")
        String name,

        @NotNull(message = "Customer type is required")
        CustomerType customerType,

        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        @Size(max = 255, message = "Email must not exceed 255 characters")
        String email,

        @Size(max = 50, message = "Phone number must not exceed 50 characters")
        String phone,

        @Size(max = 500, message = "Billing address must not exceed 500 characters")
        String billingAddress,

        @Size(max = 500, message = "Shipping address must not exceed 500 characters")
        String shippingAddress,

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

        Boolean active
) {
}
