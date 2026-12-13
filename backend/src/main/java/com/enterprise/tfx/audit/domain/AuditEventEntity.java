package com.enterprise.tfx.audit.domain;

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
public class AuditEventEntity implements Persistable<UUID> {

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

    public AuditEventEntity(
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

    public UUID getEventId() {
        return eventId;
    }

    public Instant getOccurredAtUtc() {
        return occurredAtUtc;
    }

    public String getActorId() {
        return actorId;
    }

    public String getActorRole() {
        return actorRole;
    }

    public String getAction() {
        return action;
    }

    public String getResourceType() {
        return resourceType;
    }

    public String getResourceId() {
        return resourceId;
    }

    public String getOutcome() {
        return outcome;
    }

    public String getTraceId() {
        return traceId;
    }

    public Map<String, Object> getRedactedDiff() {
        return redactedDiff;
    }
}
