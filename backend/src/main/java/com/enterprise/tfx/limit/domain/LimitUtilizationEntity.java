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
@Table(name = "limit_utilizations")
public class LimitUtilizationEntity {

    @Id
    @Column(name = "utilization_id", nullable = false, updatable = false)
    private UUID utilizationId;

    @Column(name = "counterparty_id", nullable = false)
    private UUID counterpartyId;

    @Column(name = "deal_id", nullable = false, unique = true)
    private UUID dealId;

    @Column(name = "reserved_amount_vnd", nullable = false, precision = 19, scale = 4)
    private java.math.BigDecimal reservedAmountVnd;

    @Column(name = "consumed_amount_vnd", nullable = false, precision = 19, scale = 4)
    private java.math.BigDecimal consumedAmountVnd;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private UtilizationStatus status;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at_utc", nullable = false, updatable = false)
    private Instant createdAtUtc;

    @Column(name = "updated_at_utc", nullable = false)
    private Instant updatedAtUtc;

    protected LimitUtilizationEntity() {
    }

    public LimitUtilizationEntity(
            UUID utilizationId,
            UUID counterpartyId,
            UUID dealId,
            java.math.BigDecimal reservedAmountVnd,
            java.math.BigDecimal consumedAmountVnd,
            UtilizationStatus status,
            Instant now
    ) {
        this.utilizationId = utilizationId;
        this.counterpartyId = counterpartyId;
        this.dealId = dealId;
        this.reservedAmountVnd = reservedAmountVnd;
        this.consumedAmountVnd = consumedAmountVnd;
        this.status = status;
        this.version = null;
        this.createdAtUtc = now;
        this.updatedAtUtc = now;
    }

    public UUID getUtilizationId() {
        return utilizationId;
    }

    public UUID getCounterpartyId() {
        return counterpartyId;
    }

    public UUID getDealId() {
        return dealId;
    }

    public java.math.BigDecimal getReservedAmountVnd() {
        return reservedAmountVnd;
    }

    public java.math.BigDecimal getConsumedAmountVnd() {
        return consumedAmountVnd;
    }

    public UtilizationStatus getStatus() {
        return status;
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
            java.math.BigDecimal reservedAmountVnd,
            java.math.BigDecimal consumedAmountVnd,
            UtilizationStatus status,
            Instant now
    ) {
        this.reservedAmountVnd = reservedAmountVnd;
        this.consumedAmountVnd = consumedAmountVnd;
        this.status = status;
        this.updatedAtUtc = now;
    }

    public enum UtilizationStatus {
        RESERVED,
        CONSUMED,
        RELEASED
    }
}