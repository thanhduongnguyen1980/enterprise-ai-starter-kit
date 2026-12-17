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
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "fx_deal_legs")
public class FxDealLegEntity implements Persistable<UUID> {

    @Id
    @Column(name = "leg_id", nullable = false, updatable = false)
    private UUID legId;

    @Column(name = "deal_id", nullable = false, updatable = false)
    private UUID dealId;

    @Column(name = "leg_number", nullable = false)
    private int legNumber;

    @Column(name = "leg_role", nullable = false, length = 16)
    private String legRole;

    @Enumerated(EnumType.STRING)
    @Column(name = "pay_receive", nullable = false, length = 16)
    private PayReceive payReceive;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "value_date", nullable = false)
    private LocalDate valueDate;

    @Transient
    private boolean newEntity = true;

    protected FxDealLegEntity() {
        this.newEntity = false;
    }

    public FxDealLegEntity(
            UUID legId,
            UUID dealId,
            int legNumber,
            String legRole,
            PayReceive payReceive,
            String currency,
            BigDecimal amount,
            LocalDate valueDate
    ) {
        this.legId = legId;
        this.dealId = dealId;
        this.legNumber = legNumber;
        this.legRole = legRole;
        this.payReceive = payReceive;
        this.currency = currency;
        this.amount = amount;
        this.valueDate = valueDate;
        this.newEntity = true;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.newEntity = false;
    }

    @Override
    public UUID getId() {
        return legId;
    }

    @Override
    public boolean isNew() {
        return newEntity;
    }

    public UUID getLegId() { return legId; }
    public UUID getDealId() { return dealId; }
    public int getLegNumber() { return legNumber; }
    public String getLegRole() { return legRole; }
    public PayReceive getPayReceive() { return payReceive; }
    public String getCurrency() { return currency; }
    public BigDecimal getAmount() { return amount; }
    public LocalDate getValueDate() { return valueDate; }
}
