package com.enterprise.tfx.fxdeal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "contractual_cashflows")
public class ContractualCashflowEntity implements Persistable<UUID> {

    @Id
    @Column(name = "cashflow_id", nullable = false, updatable = false)
    private UUID cashflowId;

    @Column(name = "deal_id", nullable = false, updatable = false)
    private UUID dealId;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", nullable = false, updatable = false, length = 16)
    private PayReceive direction;

    @Column(name = "currency", nullable = false, updatable = false, length = 3)
    private String currency;

    @Column(name = "amount", nullable = false, updatable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "value_date", nullable = false, updatable = false)
    private LocalDate valueDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private CashflowStatus status;

    @Column(name = "created_at_utc", nullable = false, updatable = false)
    private Instant createdAtUtc;

    @Column(name = "updated_at_utc", nullable = false)
    private Instant updatedAtUtc;

    @Transient
    private boolean newEntity = true;

    protected ContractualCashflowEntity() {
        this.newEntity = false;
    }

    public ContractualCashflowEntity(
            UUID cashflowId,
            UUID dealId,
            PayReceive direction,
            String currency,
            BigDecimal amount,
            LocalDate valueDate,
            Instant now
    ) {
        this.cashflowId = cashflowId;
        this.dealId = dealId;
        this.direction = direction;
        this.currency = currency;
        this.amount = amount;
        this.valueDate = valueDate;
        this.status = CashflowStatus.SCHEDULED;
        this.createdAtUtc = now;
        this.updatedAtUtc = now;
        this.newEntity = true;
    }

    public void markCancelled(Instant now) {
        this.status = CashflowStatus.CANCELLED;
        this.updatedAtUtc = now;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.newEntity = false;
    }

    @Override
    public UUID getId() {
        return cashflowId;
    }

    @Override
    public boolean isNew() {
        return newEntity;
    }

    public UUID getCashflowId() { return cashflowId; }
    public UUID getDealId() { return dealId; }
    public PayReceive getDirection() { return direction; }
    public String getCurrency() { return currency; }
    public BigDecimal getAmount() { return amount; }
    public LocalDate getValueDate() { return valueDate; }
    public CashflowStatus getStatus() { return status; }
    public Instant getCreatedAtUtc() { return createdAtUtc; }
    public Instant getUpdatedAtUtc() { return updatedAtUtc; }
}
