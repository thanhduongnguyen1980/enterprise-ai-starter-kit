package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.ErrorCode;

public enum AuthErrorCode implements ErrorCode {
    AUTH_INVALID_CREDENTIALS("https://errors.enterprise.internal/auth-invalid-credentials", "Authentication Failed"),
    AUTH_TOKEN_EXPIRED("https://errors.enterprise.internal/auth-token-expired", "Token Expired"),
    AUTH_TOKEN_REUSE_DETECTED("https://errors.enterprise.internal/auth-token-reuse-detected", "Token Reuse Detected"),
    AUTH_ACCOUNT_LOCKED("https://errors.enterprise.internal/auth-account-locked", "Account Locked"),
    AUTH_TEMP_PASSWORD_EXPIRED(
            "https://errors.enterprise.internal/auth-temp-password-expired",
            "Temporary Password Expired"
    ),
    PASSWORD_POLICY_VIOLATION("https://errors.enterprise.internal/password-policy-violation", "Password Policy Violation");

    private final String typeUri;
    private final String defaultTitle;

    AuthErrorCode(String typeUri, String defaultTitle) {
        this.typeUri = typeUri;
        this.defaultTitle = defaultTitle;
    }

    @Override
    public String code() {
        return name();
    }

    @Override
    public String typeUri() {
        return typeUri;
    }

    @Override
    public String defaultTitle() {
        return defaultTitle;
    }
}
