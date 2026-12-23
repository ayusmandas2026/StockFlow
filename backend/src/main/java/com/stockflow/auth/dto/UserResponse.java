package com.stockflow.auth.dto;

import java.time.Instant;
import java.util.List;

public record UserResponse(
        Long id,
        String email,
        String fullName,
        boolean enabled,
        List<String> roles,
        Instant createdAt,
        Instant updatedAt
) {
}
