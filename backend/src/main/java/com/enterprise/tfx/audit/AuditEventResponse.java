package com.enterprise.tfx.audit;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record AuditEventResponse(
        UUID eventId,
        Instant occurredAtUtc,
        String actorId,
        String actorRole,
        String action,
        String resourceType,
        String resourceId,
        String outcome,
        String traceId,
        Map<String, Object> redactedDiff
) {
    static AuditEventResponse from(AuditEventEntity entity) {
        return new AuditEventResponse(
                entity.getEventId(),
                entity.getOccurredAtUtc(),
                entity.getActorId(),
                entity.getActorRole(),
                entity.getAction(),
                entity.getResourceType(),
                entity.getResourceId(),
                entity.getOutcome(),
                entity.getTraceId(),
                entity.getRedactedDiff() == null ? Map.of() : entity.getRedactedDiff()
        );
    }
}
