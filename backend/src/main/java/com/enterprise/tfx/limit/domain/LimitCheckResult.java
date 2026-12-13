package com.enterprise.tfx.limit.domain;

public record LimitCheckResult(
        LimitDecision decision,
        String detail
) {
    public enum LimitDecision {
        SKIPPED_MVP,
        RESERVED,
        CONSUMED,
        RELEASED,
        EXCEEDED,
        UNAVAILABLE
    }

    public static LimitCheckResult skippedMvp() {
        return new LimitCheckResult(
                LimitDecision.SKIPPED_MVP,
                "Pre-trade counterparty limit check is deferred to Wave 2B (ADR-0004)."
        );
    }
}
