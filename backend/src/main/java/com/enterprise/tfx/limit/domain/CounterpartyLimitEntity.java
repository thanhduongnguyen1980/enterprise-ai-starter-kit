package com.enterprise.tfx.limit.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "counterparty_limits")
public class CounterpartyLimitEntity {

    @Id
    @Column(name = "limit_id", nullable = false, updatable = false)
    private UUID limitId;

    @Column(name = "counterparty_id", nullable = false)
    private UUID counterpartyId;

    @Column(name = "tier", nullable = false)
    private Integer tier;

    @Column(name = "limit_currency", nullable = false, length = 3)
    private String limitCurrency;

    @Column(name = "limit_amount_vnd", nullable = false, precision = 19, scale = 4)
    private java.math.BigDecimal limitAmountVnd;

    @Column(name = "warning_threshold_pct", nullable = false, precision = 5, scale = 2)
    private java.math.BigDecimal warningThresholdPct;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private LimitStatus status;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at_utc", nullable = false, updatable = false)
    private Instant createdAtUtc;

    @Column(name = "updated_at_utc", nullable = false)
    private Instant updatedAtUtc;

    protected CounterpartyLimitEntity() {
    }

    public CounterpartyLimitEntity(
            UUID limitId,
            UUID counterpartyId,
            Integer tier,
            String limitCurrency,
            java.math.BigDecimal limitAmountVnd,
            java.math.BigDecimal warningThresholdPct,
            LimitStatus status,
            Instant now
    ) {
        this.limitId = limitId;
        this.counterpartyId = counterpartyId;
        this.tier = tier;
        this.limitCurrency = limitCurrency;
        this.limitAmountVnd = limitAmountVnd;
        this.warningThresholdPct = warningThresholdPct;
        this.status = status;
        this.version = null;
        this.createdAtUtc = now;
        this.updatedAtUtc = now;
    }

    public UUID getLimitId() {
        return limitId;
    }

    public UUID getCounterpartyId() {
        return counterpartyId;
    }

    public Integer getTier() {
        return tier;
    }

    public String getLimitCurrency() {
        return limitCurrency;
    }

    public java.math.BigDecimal getLimitAmountVnd() {
        return limitAmountVnd;
    }

    public java.math.BigDecimal getWarningThresholdPct() {
        return warningThresholdPct;
    }

    public LimitStatus getStatus() {
        return status;
    }

    public boolean isActive() {
        return status == LimitStatus.ACTIVE;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAtUtc() {
        return createdAtUtc;
    }

    public Instant getUpdatedAtUtc() {
        return updatedAtUtc;
    }

    public void update(
            Integer tier,
            String limitCurrency,
            java.math.BigDecimal limitAmountVnd,
            java.math.BigDecimal warningThresholdPct,
            LimitStatus status,
            Instant now
    ) {
        this.tier = tier;
        this.limitCurrency = limitCurrency;
        this.limitAmountVnd = limitAmountVnd;
        this.warningThresholdPct = warningThresholdPct;
        this.status = status;
        this.updatedAtUtc = now;
    }

    public enum LimitStatus {
        ACTIVE,
        INACTIVE
    }
}