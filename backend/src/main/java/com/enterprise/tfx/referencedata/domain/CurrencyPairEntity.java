package com.enterprise.tfx.referencedata.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "currency_pairs")
public class CurrencyPairEntity {

    @Id
    @Column(name = "pair_id", nullable = false, updatable = false)
    private UUID pairId;

    @Column(name = "symbol", nullable = false, unique = true, length = 7)
    private String symbol;

    @Column(name = "base_currency", nullable = false, length = 3)
    private String baseCurrency;

    @Column(name = "quote_currency", nullable = false, length = 3)
    private String quoteCurrency;

    @Column(name = "spot_lag_days", nullable = false)
    private int spotLagDays;

    @Column(name = "rate_scale", nullable = false)
    private int rateScale;

    @Column(name = "market_reference_rate", precision = 19, scale = 6)
    private BigDecimal marketReferenceRate;

    @Column(name = "max_tolerance_bps", nullable = false)
    private int maxToleranceBps;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private ReferenceDataStatus status;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at_utc", nullable = false, updatable = false)
    private Instant createdAtUtc;

    @Column(name = "updated_at_utc", nullable = false)
    private Instant updatedAtUtc;

    protected CurrencyPairEntity() {
    }

    public CurrencyPairEntity(
            UUID pairId,
            String symbol,
            String baseCurrency,
            String quoteCurrency,
            int spotLagDays,
            int rateScale,
            BigDecimal marketReferenceRate,
            int maxToleranceBps,
            ReferenceDataStatus status,
            Instant now
    ) {
        this.pairId = pairId;
        this.symbol = symbol;
        this.baseCurrency = baseCurrency;
        this.quoteCurrency = quoteCurrency;
        this.spotLagDays = spotLagDays;
        this.rateScale = rateScale;
        this.marketReferenceRate = marketReferenceRate;
        this.maxToleranceBps = maxToleranceBps;
        this.status = status;
        this.version = null;
        this.createdAtUtc = now;
        this.updatedAtUtc = now;
    }

    public UUID getPairId() {
        return pairId;
    }

    public String getSymbol() {
        return symbol;
    }

    public String getBaseCurrency() {
        return baseCurrency;
    }

    public String getQuoteCurrency() {
        return quoteCurrency;
    }

    public int getSpotLagDays() {
        return spotLagDays;
    }

    public int getRateScale() {
        return rateScale;
    }

    public BigDecimal getMarketReferenceRate() {
        return marketReferenceRate;
    }

    public int getMaxToleranceBps() {
        return maxToleranceBps;
    }

    public ReferenceDataStatus getStatus() {
        return status;
    }

    public boolean isActive() {
        return status == ReferenceDataStatus.ACTIVE;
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
            int spotLagDays,
            int rateScale,
            BigDecimal marketReferenceRate,
            int maxToleranceBps,
            ReferenceDataStatus status,
            Instant now
    ) {
        this.spotLagDays = spotLagDays;
        this.rateScale = rateScale;
        this.marketReferenceRate = marketReferenceRate;
        this.maxToleranceBps = maxToleranceBps;
        this.status = status;
        this.updatedAtUtc = now;
    }
}
