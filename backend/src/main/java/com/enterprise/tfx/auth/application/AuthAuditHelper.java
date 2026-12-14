package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.audit.AuditEventRecord;
import com.enterprise.tfx.audit.AuditEventRecord.AuditOutcome;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

final class AuthAuditHelper {

    private AuthAuditHelper() {
    }

    static AuditEventRecord build(
            Instant occurredAt,
            String actorId,
            String actorRole,
            String action,
            String resourceType,
            String resourceId,
            AuditOutcome outcome,
            ClientContext clientContext,
            Map<String, Object> metadata
    ) {
        Map<String, Object> payload = new LinkedHashMap<>();
        if (metadata != null) {
            payload.putAll(metadata);
        }
        if (clientContext.clientIpMasked() != null) {
            payload.put("clientIpMasked", clientContext.clientIpMasked());
        }
        return new AuditEventRecord(
                UUID.randomUUID(),
                occurredAt,
                actorId,
                actorRole,
                action,
                resourceType,
                resourceId,
                outcome,
                clientContext.traceId(),
                payload
        );
    }

    static String primaryRole(AuthenticatedUser user) {
        return user.roles().stream().sorted().findFirst().orElse("UNASSIGNED");
    }
}
