package com.enterprise.tfx.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "audit_events")
class AuditEventEntity implements Persistable<UUID> {

    @Id
    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID eventId;

    @Column(name = "occurred_at_utc", nullable = false, updatable = false)
    private Instant occurredAtUtc;

    @Column(name = "actor_id", nullable = false, updatable = false, length = 128)
    private String actorId;

    @Column(name = "actor_role", nullable = false, updatable = false, length = 64)
    private String actorRole;

    @Column(name = "action", nullable = false, updatable = false, length = 64)
    private String action;

    @Column(name = "resource_type", nullable = false, updatable = false, length = 64)
    private String resourceType;

    @Column(name = "resource_id", nullable = false, updatable = false, length = 128)
    private String resourceId;

    @Column(name = "outcome", nullable = false, updatable = false, length = 16)
    private String outcome;

    @Column(name = "trace_id", nullable = false, updatable = false, length = 64)
    private String traceId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "redacted_diff", nullable = false, updatable = false, columnDefinition = "jsonb")
    private Map<String, Object> redactedDiff;

    protected AuditEventEntity() {
    }

    AuditEventEntity(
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
        this.eventId = eventId;
        this.occurredAtUtc = occurredAtUtc;
        this.actorId = actorId;
        this.actorRole = actorRole;
        this.action = action;
        this.resourceType = resourceType;
        this.resourceId = resourceId;
        this.outcome = outcome;
        this.traceId = traceId;
        this.redactedDiff = redactedDiff;
    }

    @Override
    public UUID getId() {
        return eventId;
    }

    @Override
    public boolean isNew() {
        // Append-only audit events are always inserted directly (never merged/updated).
        return true;
    }

    UUID getEventId() {
        return eventId;
    }

    Instant getOccurredAtUtc() {
        return occurredAtUtc;
    }

    String getActorId() {
        return actorId;
    }

    String getActorRole() {
        return actorRole;
    }

    String getAction() {
        return action;
    }

    String getResourceType() {
        return resourceType;
    }

    String getResourceId() {
        return resourceId;
    }

    String getOutcome() {
        return outcome;
    }

    String getTraceId() {
        return traceId;
    }

    Map<String, Object> getRedactedDiff() {
        return redactedDiff;
    }
}
