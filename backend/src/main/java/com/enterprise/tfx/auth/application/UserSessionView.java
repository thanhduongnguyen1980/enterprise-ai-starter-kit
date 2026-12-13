package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.auth.domain.SessionStatus;
import java.time.Instant;
import java.util.UUID;

public record UserSessionView(
        UUID sessionId,
        SessionStatus status,
        Instant issuedAtUtc,
        Instant expiresAtUtc,
        String clientIpMasked,
        String userAgentSummary,
        boolean current
) {
}
