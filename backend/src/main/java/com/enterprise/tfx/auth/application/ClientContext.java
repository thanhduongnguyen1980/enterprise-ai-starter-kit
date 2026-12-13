package com.enterprise.tfx.auth.application;

public record ClientContext(
        String clientIpMasked,
        String userAgentSummary,
        String traceId
) {
    public ClientContext {
        traceId = (traceId == null || traceId.isBlank()) ? "unknown" : traceId;
    }
}
