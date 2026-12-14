package com.enterprise.tfx.auth.api;

import com.enterprise.tfx.auth.application.AuthTokenResult;
import com.enterprise.tfx.auth.application.UserProfileResponse;

public record LoginResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        UserProfileResponse user
) {
    public static LoginResponse from(AuthTokenResult result) {
        return new LoginResponse(
                result.accessToken(),
                "Bearer",
                result.expiresInSeconds(),
                result.user()
        );
    }

    @Override
    public String toString() {
        return "LoginResponse[accessToken=[REDACTED], tokenType=" + tokenType
                + ", expiresInSeconds=" + expiresInSeconds
                + ", user=" + (user == null ? null : user.username()) + "]";
    }
}
