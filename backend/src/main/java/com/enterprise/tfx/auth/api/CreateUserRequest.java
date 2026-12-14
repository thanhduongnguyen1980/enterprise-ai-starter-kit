package com.enterprise.tfx.auth.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record CreateUserRequest(
        @NotBlank(message = "username is required")
        @Size(min = 3, max = 64, message = "username must be between 3 and 64 characters")
        @Pattern(regexp = "^[a-zA-Z0-9._-]+$", message = "username may only contain letters, digits, '.', '_', or '-'")
        String username,

        @NotBlank(message = "fullName is required")
        @Size(min = 2, max = 128, message = "fullName must be between 2 and 128 characters")
        String fullName,

        @NotBlank(message = "email is required")
        @Email(message = "email must be a valid email address")
        @Size(max = 160, message = "email must not exceed 160 characters")
        String email,

        @NotEmpty(message = "at least one roleCode is required")
        List<@NotBlank(message = "roleCode must not be blank") @Size(max = 32) String> roleCodes,

        List<@NotNull(message = "deskId must not be null") UUID> deskIds
) {
}
