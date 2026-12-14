package com.enterprise.tfx.auth.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank(message = "currentPassword is required")
        @Size(min = 1, max = 128, message = "currentPassword must be between 1 and 128 characters")
        String currentPassword,

        @NotBlank(message = "newPassword is required")
        @Size(min = 12, max = 128, message = "newPassword must be between 12 and 128 characters")
        String newPassword
) {
    @Override
    public String toString() {
        return "ChangePasswordRequest[currentPassword=[REDACTED], newPassword=[REDACTED]]";
    }
}
