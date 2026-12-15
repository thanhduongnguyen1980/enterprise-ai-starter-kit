package com.enterprise.tfx.auth.api;

import com.enterprise.tfx.auth.domain.RoleStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateRoleRequest(
        @NotBlank(message = "name is required")
        @Size(min = 2, max = 64, message = "name must be between 2 and 64 characters")
        String name,

        @Size(max = 255, message = "description must not exceed 255 characters")
        String description,

        @NotNull(message = "status is required")
        RoleStatus status,

        @NotBlank(message = "reason is required")
        @Size(min = 3, max = 500, message = "reason must be between 3 and 500 characters")
        String reason,

        @NotNull(message = "expectedVersion is required")
        @Min(value = 0, message = "expectedVersion must be >= 0")
        Long expectedVersion
) {
}
