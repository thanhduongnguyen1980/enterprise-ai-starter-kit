package com.enterprise.tfx.common.api;

public enum ApiErrorCode {
    VALIDATION_ERROR("https://errors.enterprise.internal/validation-failed", "Validation Failed"),
    AUTH_INVALID_CREDENTIALS("https://errors.enterprise.internal/auth-invalid-credentials", "Authentication Failed"),
    AUTH_TOKEN_EXPIRED("https://errors.enterprise.internal/auth-token-expired", "Token Expired"),
    AUTH_TOKEN_REUSE_DETECTED("https://errors.enterprise.internal/auth-token-reuse-detected", "Token Reuse Detected"),
    AUTH_ACCOUNT_LOCKED("https://errors.enterprise.internal/auth-account-locked", "Account Locked"),
    FORBIDDEN_ACCESS("https://errors.enterprise.internal/forbidden-access", "Forbidden"),
    FORBIDDEN_DESK_SCOPE("https://errors.enterprise.internal/forbidden-desk-scope", "Desk Scope Violation"),
    MAKER_CHECKER_VIOLATION("https://errors.enterprise.internal/maker-checker-violation", "Maker-Checker Violation"),
    RESOURCE_NOT_FOUND("https://errors.enterprise.internal/resource-not-found", "Resource Not Found"),
    IDEMPOTENCY_CONFLICT("https://errors.enterprise.internal/idempotency-conflict", "Idempotency Conflict"),
    IDEMPOTENCY_IN_PROGRESS("https://errors.enterprise.internal/idempotency-in-progress", "Request In Progress"),
    CONCURRENT_MODIFICATION("https://errors.enterprise.internal/concurrent-modification", "Concurrent Modification"),
    INVALID_STATE_TRANSITION("https://errors.enterprise.internal/invalid-state-transition", "Invalid State Transition"),
    BUSINESS_RULE_VIOLATION("https://errors.enterprise.internal/business-rule-violation", "Business Rule Violation"),
    LIMIT_EXCEEDED("https://errors.enterprise.internal/limit-exceeded", "Counterparty Limit Exceeded"),
    LIMIT_SERVICE_UNAVAILABLE("https://errors.enterprise.internal/limit-service-unavailable", "Limit Service Unavailable"),
    INTERNAL_SERVER_ERROR("https://errors.enterprise.internal/internal-server-error", "Internal Server Error");

    private final String typeUri;
    private final String defaultTitle;

    ApiErrorCode(String typeUri, String defaultTitle) {
        this.typeUri = typeUri;
        this.defaultTitle = defaultTitle;
    }

    public String typeUri() {
        return typeUri;
    }

    public String defaultTitle() {
        return defaultTitle;
    }
}
