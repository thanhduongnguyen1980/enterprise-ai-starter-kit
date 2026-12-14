package com.enterprise.tfx.auth.application;

import java.time.Instant;

public record CreateUserResponse(
        AdminUserDetailResponse user,
        String temporaryPassword,
        Instant temporaryPasswordExpiresAtUtc
) {
    @Override
    public String toString() {
        return "CreateUserResponse[userId=" + (user == null ? null : user.userId())
                + ", temporaryPassword=[REDACTED], temporaryPasswordExpiresAtUtc="
                + temporaryPasswordExpiresAtUtc + "]";
    }
}
