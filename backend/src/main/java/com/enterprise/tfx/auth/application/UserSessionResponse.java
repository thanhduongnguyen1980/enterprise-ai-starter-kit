package com.enterprise.tfx.auth.application;

import java.time.Instant;
import java.util.UUID;

public record UserSessionResponse(
        UUID sessionId,
        String status,
        Instant issuedAtUtc,
        Instant expiresAtUtc,
        String clientIpMasked,
        String userAgentSummary,
        boolean current
) {
}
