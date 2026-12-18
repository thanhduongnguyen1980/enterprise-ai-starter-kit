package com.enterprise.tfx.common.api;

public enum CommonErrorCode implements ErrorCode {
    VALIDATION_ERROR("https://errors.enterprise.internal/validation-failed", "Validation Failed"),
    AUTH_INVALID_CREDENTIALS("https://errors.enterprise.internal/auth-invalid-credentials", "Authentication Failed"),
    AUTH_TOKEN_EXPIRED("https://errors.enterprise.internal/auth-token-expired", "Token Expired"),
    AUTH_PASSWORD_CHANGE_REQUIRED(
            "https://errors.enterprise.internal/auth-password-change-required",
            "Password Change Required"
    ),
    FORBIDDEN_ACCESS("https://errors.enterprise.internal/forbidden-access", "Forbidden"),
    FORBIDDEN_DESK_SCOPE("https://errors.enterprise.internal/forbidden-desk-scope", "Desk Scope Violation"),
    RESOURCE_NOT_FOUND("https://errors.enterprise.internal/resource-not-found", "Resource Not Found"),
    METHOD_NOT_ALLOWED("https://errors.enterprise.internal/method-not-allowed", "Method Not Allowed"),
    UNSUPPORTED_MEDIA_TYPE("https://errors.enterprise.internal/unsupported-media-type", "Unsupported Media Type"),
    IDEMPOTENCY_CONFLICT("https://errors.enterprise.internal/idempotency-conflict", "Idempotency Conflict"),
    IDEMPOTENCY_IN_PROGRESS("https://errors.enterprise.internal/idempotency-in-progress", "Idempotent Request In Progress"),
    CONCURRENT_MODIFICATION("https://errors.enterprise.internal/concurrent-modification", "Concurrent Modification"),
    BUSINESS_RULE_VIOLATION("https://errors.enterprise.internal/business-rule-violation", "Business Rule Violation"),
    INTERNAL_SERVER_ERROR("https://errors.enterprise.internal/internal-server-error", "Internal Server Error");

    private final String typeUri;
    private final String defaultTitle;

    CommonErrorCode(String typeUri, String defaultTitle) {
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
