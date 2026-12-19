package com.enterprise.tfx.limit.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "limit_breach_events")
public class LimitBreachEventEntity {

    @Id
    @Column(name = "breach_id", nullable = false, updatable = false)
    private UUID breachId;

    @Column(name = "counterparty_id", nullable = false)
    private UUID counterpartyId;

    @Column(name = "deal_id", nullable = false)
    private UUID dealId;

    @Enumerated(EnumType.STRING)
    @Column(name = "breach_type", nullable = false, length = 32)
    private BreachType breachType;

    @Column(name = "requested_amount_vnd", nullable = false, precision = 19, scale = 4)
    private java.math.BigDecimal requestedAmountVnd;

    @Column(name = "available_limit_vnd", nullable = false, precision = 19, scale = 4)
    private java.math.BigDecimal availableLimitVnd;

    @Column(name = "current_utilization_vnd", nullable = false, precision = 19, scale = 4)
    private java.math.BigDecimal currentUtilizationVnd;

    @Column(name = "limit_amount_vnd", nullable = false, precision = 19, scale = 4)
    private java.math.BigDecimal limitAmountVnd;

    @Column(name = "override_user_id")
    private UUID overrideUserId;

    @Column(name = "override_reason", length = 512)
    private String overrideReason;

    @Column(name = "occurred_at_utc", nullable = false)
    private Instant occurredAtUtc;

    protected LimitBreachEventEntity() {
    }

    public LimitBreachEventEntity(
            UUID breachId,
            UUID counterpartyId,
            UUID dealId,
            BreachType breachType,
            java.math.BigDecimal requestedAmountVnd,
            java.math.BigDecimal availableLimitVnd,
            java.math.BigDecimal currentUtilizationVnd,
            java.math.BigDecimal limitAmountVnd,
            UUID overrideUserId,
            String overrideReason,
            Instant occurredAtUtc
    ) {
        this.breachId = breachId;
        this.counterpartyId = counterpartyId;
        this.dealId = dealId;
        this.breachType = breachType;
        this.requestedAmountVnd = requestedAmountVnd;
        this.availableLimitVnd = availableLimitVnd;
        this.currentUtilizationVnd = currentUtilizationVnd;
        this.limitAmountVnd = limitAmountVnd;
        this.overrideUserId = overrideUserId;
        this.overrideReason = overrideReason;
        this.occurredAtUtc = occurredAtUtc;
    }

    public UUID getBreachId() {
        return breachId;
    }

    public UUID getCounterpartyId() {
        return counterpartyId;
    }

    public UUID getDealId() {
        return dealId;
    }

    public BreachType getBreachType() {
        return breachType;
    }

    public java.math.BigDecimal getRequestedAmountVnd() {
        return requestedAmountVnd;
    }

    public java.math.BigDecimal getAvailableLimitVnd() {
        return availableLimitVnd;
    }

    public java.math.BigDecimal getCurrentUtilizationVnd() {
        return currentUtilizationVnd;
    }

    public java.math.BigDecimal getLimitAmountVnd() {
        return limitAmountVnd;
    }

    public UUID getOverrideUserId() {
        return overrideUserId;
    }

    public String getOverrideReason() {
        return overrideReason;
    }

    public Instant getOccurredAtUtc() {
        return occurredAtUtc;
    }

    public enum BreachType {
        EXCEEDED,
        WARNING,
        OVERRIDE,
        UNAVAILABLE
    }
}