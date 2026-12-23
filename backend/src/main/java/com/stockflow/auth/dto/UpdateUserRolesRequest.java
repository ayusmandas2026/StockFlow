package com.stockflow.auth.dto;

import com.stockflow.auth.entity.RoleName;
import jakarta.validation.constraints.NotEmpty;
import java.util.Set;

public record UpdateUserRolesRequest(
        @NotEmpty(message = "At least one role is required")
        Set<RoleName> roles
) {
}
