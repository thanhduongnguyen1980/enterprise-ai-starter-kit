package com.enterprise.tfx.fxdeal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "trade_events")
public class TradeEventEntity implements Persistable<UUID> {

    @Id
    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID eventId;

    @Column(name = "deal_id", nullable = false, updatable = false)
    private UUID dealId;

    @Column(name = "trade_version", nullable = false, updatable = false)
    private int tradeVersion;

    @Column(name = "event_type", nullable = false, updatable = false, length = 48)
    private String eventType;

    @Column(name = "from_status", updatable = false, length = 24)
    private String fromStatus;

    @Column(name = "to_status", nullable = false, updatable = false, length = 24)
    private String toStatus;

    @Column(name = "actor_id", nullable = false, updatable = false)
    private UUID actorId;

    @Column(name = "reason", updatable = false, length = 500)
    private String reason;

    @Column(name = "trace_id", nullable = false, updatable = false, length = 64)
    private String traceId;

    @Column(name = "occurred_at_utc", nullable = false, updatable = false)
    private Instant occurredAtUtc;

    protected TradeEventEntity() {
    }

    public TradeEventEntity(
            UUID eventId,
            UUID dealId,
            int tradeVersion,
            String eventType,
            String fromStatus,
            String toStatus,
            UUID actorId,
            String reason,
            String traceId,
            Instant occurredAtUtc
    ) {
        this.eventId = eventId;
        this.dealId = dealId;
        this.tradeVersion = tradeVersion;
        this.eventType = eventType;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.actorId = actorId;
        this.reason = reason;
        this.traceId = traceId;
        this.occurredAtUtc = occurredAtUtc;
    }

    @Override
    public UUID getId() {
        return eventId;
    }

    @Override
    public boolean isNew() {
        return true;
    }

    public UUID getEventId() { return eventId; }
    public UUID getDealId() { return dealId; }
    public int getTradeVersion() { return tradeVersion; }
    public String getEventType() { return eventType; }
    public String getFromStatus() { return fromStatus; }
    public String getToStatus() { return toStatus; }
    public UUID getActorId() { return actorId; }
    public String getReason() { return reason; }
    public String getTraceId() { return traceId; }
    public Instant getOccurredAtUtc() { return occurredAtUtc; }
}
