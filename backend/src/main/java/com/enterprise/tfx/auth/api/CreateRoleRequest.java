package com.enterprise.tfx.auth.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateRoleRequest(
        @NotBlank(message = "code is required")
        @Size(min = 3, max = 32, message = "code must be between 3 and 32 characters")
        @Pattern(regexp = "^[A-Z][A-Z0-9_]{2,31}$", message = "code must be uppercase alphanumeric with underscores")
        String code,

        @NotBlank(message = "name is required")
        @Size(min = 2, max = 64, message = "name must be between 2 and 64 characters")
        String name,

        @Size(max = 255, message = "description must not exceed 255 characters")
        String description,

        @NotBlank(message = "reason is required")
        @Size(min = 3, max = 500, message = "reason must be between 3 and 500 characters")
        String reason
) {
}
