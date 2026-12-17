package com.enterprise.tfx.fxdeal.domain;

import com.enterprise.tfx.common.api.ErrorCode;

public enum FxDealErrorCode implements ErrorCode {
    MAKER_CHECKER_VIOLATION(
            "https://errors.enterprise.internal/maker-checker-violation",
            "Maker-Checker Violation"
    ),
    INVALID_STATE_TRANSITION(
            "https://errors.enterprise.internal/invalid-state-transition",
            "Invalid State Transition"
    ),
    BUSINESS_RULE_VIOLATION(
            "https://errors.enterprise.internal/business-rule-violation",
            "Business Rule Violation"
    ),
    LIMIT_EXCEEDED(
            "https://errors.enterprise.internal/limit-exceeded",
            "Counterparty Limit Exceeded"
    ),
    LIMIT_SERVICE_UNAVAILABLE(
            "https://errors.enterprise.internal/limit-service-unavailable",
            "Limit Service Unavailable"
    );

    private final String typeUri;
    private final String defaultTitle;

    FxDealErrorCode(String typeUri, String defaultTitle) {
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
