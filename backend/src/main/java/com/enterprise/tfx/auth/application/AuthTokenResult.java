package com.enterprise.tfx.auth.application;

public record AuthTokenResult(
        String accessToken,
        long expiresInSeconds,
        String rawRefreshToken,
        UserProfileResponse user
) {
    @Override
    public String toString() {
        return "AuthTokenResult[accessToken=[REDACTED], expiresInSeconds=" + expiresInSeconds
                + ", rawRefreshToken=[REDACTED], user=" + (user == null ? null : user.username()) + "]";
    }
}
