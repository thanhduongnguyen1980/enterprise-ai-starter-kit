package com.enterprise.tfx.common.outbox;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "outbox_events")
public class OutboxEventEntity implements Persistable<UUID> {

    @Id
    @Column(name = "outbox_id", nullable = false, updatable = false)
    private UUID outboxId;

    @Column(name = "aggregate_type", nullable = false, updatable = false, length = 64)
    private String aggregateType;

    @Column(name = "aggregate_id", nullable = false, updatable = false)
    private UUID aggregateId;

    @Column(name = "event_type", nullable = false, updatable = false, length = 96)
    private String eventType;

    @Column(name = "event_version", nullable = false, updatable = false)
    private int eventVersion;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload", nullable = false, updatable = false, columnDefinition = "jsonb")
    private Map<String, Object> payload;

    @Column(name = "trace_id", nullable = false, updatable = false, length = 64)
    private String traceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private OutboxStatus status;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Column(name = "occurred_at_utc", nullable = false, updatable = false)
    private Instant occurredAtUtc;

    @Column(name = "available_at_utc", nullable = false)
    private Instant availableAtUtc;

    @Column(name = "published_at_utc")
    private Instant publishedAtUtc;

    @Column(name = "created_at_utc", nullable = false, updatable = false)
    private Instant createdAtUtc;

    @Column(name = "updated_at_utc", nullable = false)
    private Instant updatedAtUtc;

    @Transient
    private boolean newEntity = true;

    protected OutboxEventEntity() {
        this.newEntity = false;
    }

    public OutboxEventEntity(
            UUID outboxId,
            String aggregateType,
            UUID aggregateId,
            String eventType,
            int eventVersion,
            Map<String, Object> payload,
            String traceId,
            Instant occurredAtUtc
    ) {
        this.outboxId = outboxId;
        this.aggregateType = aggregateType;
        this.aggregateId = aggregateId;
        this.eventType = eventType;
        this.eventVersion = eventVersion;
        this.payload = payload;
        this.traceId = traceId;
        this.status = OutboxStatus.PENDING;
        this.retryCount = 0;
        this.occurredAtUtc = occurredAtUtc;
        this.availableAtUtc = occurredAtUtc;
        this.createdAtUtc = occurredAtUtc;
        this.updatedAtUtc = occurredAtUtc;
        this.newEntity = true;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.newEntity = false;
    }

    @Override
    public UUID getId() {
        return outboxId;
    }

    @Override
    public boolean isNew() {
        return newEntity;
    }

    public void markPublished(Instant now) {
        this.status = OutboxStatus.PUBLISHED;
        this.publishedAtUtc = now;
        this.lastError = null;
        this.updatedAtUtc = now;
    }

    public void markArchived(Instant now) {
        this.status = OutboxStatus.ARCHIVED_MVP;
        this.lastError = null;
        this.updatedAtUtc = now;
    }

    public void markRetryFailed(String errorSummary, Instant nextAvailableAtUtc, Instant now, boolean terminal) {
        this.retryCount++;
        this.lastError = errorSummary != null && errorSummary.length() > 500
                ? errorSummary.substring(0, 500)
                : errorSummary;
        this.status = terminal ? OutboxStatus.FAILED : OutboxStatus.PENDING;
        this.availableAtUtc = nextAvailableAtUtc;
        this.updatedAtUtc = now;
    }

    public UUID getOutboxId() {
        return outboxId;
    }

    public String getAggregateType() {
        return aggregateType;
    }

    public UUID getAggregateId() {
        return aggregateId;
    }

    public String getEventType() {
        return eventType;
    }

    public int getEventVersion() {
        return eventVersion;
    }

    public Map<String, Object> getPayload() {
        return payload;
    }

    public String getTraceId() {
        return traceId;
    }

    public OutboxStatus getStatus() {
        return status;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public String getLastError() {
        return lastError;
    }

    public Instant getOccurredAtUtc() {
        return occurredAtUtc;
    }

    public Instant getAvailableAtUtc() {
        return availableAtUtc;
    }

    public Instant getPublishedAtUtc() {
        return publishedAtUtc;
    }

    public Instant getCreatedAtUtc() {
        return createdAtUtc;
    }

    public Instant getUpdatedAtUtc() {
        return updatedAtUtc;
    }
}
