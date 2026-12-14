package com.enterprise.tfx.auth.api;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record UpdateUserRolesRequest(
        @NotEmpty(message = "at least one roleCode is required")
        List<@NotBlank(message = "roleCode must not be blank") @Size(max = 32) String> roleCodes,

        List<@NotNull(message = "deskId must not be null") UUID> deskIds,

        @NotBlank(message = "reason is required")
        @Size(min = 3, max = 500, message = "reason must be between 3 and 500 characters")
        String reason,

        @NotNull(message = "expectedVersion is required")
        @Min(value = 0, message = "expectedVersion must be non-negative")
        Long expectedVersion
) {
}
