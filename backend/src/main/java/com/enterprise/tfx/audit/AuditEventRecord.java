package com.enterprise.tfx.audit;

import com.enterprise.tfx.common.observability.MaskingUtils;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record AuditEventRecord(
        UUID eventId,
        Instant occurredAtUtc,
        String actorId,
        String actorRole,
        String action,
        String resourceType,
        String resourceId,
        AuditOutcome outcome,
        String traceId,
        Map<String, Object> redactedDiff
) {
    public enum AuditOutcome {
        SUCCESS,
        DENIED,
        FAILED
    }

    public AuditEventRecord {
        redactedDiff = MaskingUtils.redactMap(redactedDiff);
    }
}
