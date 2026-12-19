package com.enterprise.tfx.limit;

public record LimitCheckResult(
        LimitDecision decision,
        String detail
) {
    public enum LimitDecision {
        SKIPPED_MVP,
        RESERVED,
        CONSUMED,
        RELEASED,
        WARNING,
        EXCEEDED,
        UNAVAILABLE
    }

    public static LimitCheckResult skippedMvp() {
        return new LimitCheckResult(
                LimitDecision.SKIPPED_MVP,
                "Pre-trade counterparty limit check is deferred to Wave 2B (ADR-0004)."
        );
    }

    public static LimitCheckResult reserved(String detail) {
        return new LimitCheckResult(LimitDecision.RESERVED, detail);
    }

    public static LimitCheckResult consumed(String detail) {
        return new LimitCheckResult(LimitDecision.CONSUMED, detail);
    }

    public static LimitCheckResult released(String detail) {
        return new LimitCheckResult(LimitDecision.RELEASED, detail);
    }

    public static LimitCheckResult exceeded(String detail) {
        return new LimitCheckResult(LimitDecision.EXCEEDED, detail);
    }

    public static LimitCheckResult unavailable(String detail) {
        return new LimitCheckResult(LimitDecision.UNAVAILABLE, detail);
    }
}
