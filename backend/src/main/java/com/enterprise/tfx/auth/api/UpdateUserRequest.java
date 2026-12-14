package com.enterprise.tfx.auth.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record UpdateUserRequest(
        @NotBlank(message = "fullName is required")
        @Size(min = 2, max = 128, message = "fullName must be between 2 and 128 characters")
        String fullName,

        @NotBlank(message = "email is required")
        @Email(message = "email must be a valid email address")
        @Size(max = 160, message = "email must not exceed 160 characters")
        String email,

        List<@NotNull(message = "deskId must not be null") UUID> deskIds,

        @NotNull(message = "expectedVersion is required")
        @Min(value = 0, message = "expectedVersion must be non-negative")
        Long expectedVersion
) {
}
