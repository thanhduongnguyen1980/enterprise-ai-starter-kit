package com.enterprise.tfx.auth.api;

public record LoginResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        UserProfileResponse user
) {
    @Override
    public String toString() {
        return "LoginResponse[accessToken=[REDACTED], tokenType=" + tokenType
                + ", expiresInSeconds=" + expiresInSeconds
                + ", user=" + (user == null ? null : user.username()) + "]";
    }
}
