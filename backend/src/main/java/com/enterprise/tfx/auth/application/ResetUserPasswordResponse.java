package com.enterprise.tfx.auth.application;

import java.time.Instant;
import java.util.UUID;

public record ResetUserPasswordResponse(
        UUID userId,
        String temporaryPassword,
        Instant expiresAtUtc,
        boolean mustChangePassword,
        int revokedSessionsCount
) {
    @Override
    public String toString() {
        return "ResetUserPasswordResponse[userId=" + userId
                + ", temporaryPassword=[REDACTED], expiresAtUtc=" + expiresAtUtc
                + ", mustChangePassword=" + mustChangePassword
                + ", revokedSessionsCount=" + revokedSessionsCount + "]";
    }
}
