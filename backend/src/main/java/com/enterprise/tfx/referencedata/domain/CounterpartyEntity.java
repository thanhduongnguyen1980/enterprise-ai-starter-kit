package com.enterprise.tfx.referencedata.domain;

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
@Table(name = "counterparties")
public class CounterpartyEntity {

    @Id
    @Column(name = "counterparty_id", nullable = false, updatable = false)
    private UUID counterpartyId;

    @Column(name = "code", nullable = false, unique = true, length = 32)
    private String code;

    @Column(name = "legal_name", nullable = false, length = 160)
    private String legalName;

    @Column(name = "bic_code", length = 11)
    private String bicCode;

    @Column(name = "party_type", nullable = false, length = 32)
    private String partyType;

    @Column(name = "risk_rating", length = 16)
    private String riskRating;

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

    protected CounterpartyEntity() {
    }

    public CounterpartyEntity(
            UUID counterpartyId,
            String code,
            String legalName,
            String bicCode,
            String partyType,
            String riskRating,
            ReferenceDataStatus status,
            Instant now
    ) {
        this.counterpartyId = counterpartyId;
        this.code = code;
        this.legalName = legalName;
        this.bicCode = bicCode;
        this.partyType = partyType;
        this.riskRating = riskRating;
        this.status = status;
        this.version = null;
        this.createdAtUtc = now;
        this.updatedAtUtc = now;
    }

    public UUID getCounterpartyId() {
        return counterpartyId;
    }

    public String getCode() {
        return code;
    }

    public String getLegalName() {
        return legalName;
    }

    public String getBicCode() {
        return bicCode;
    }

    public String getPartyType() {
        return partyType;
    }

    public String getRiskRating() {
        return riskRating;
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
            String legalName,
            String bicCode,
            String partyType,
            String riskRating,
            ReferenceDataStatus status,
            Instant now
    ) {
        this.legalName = legalName;
        this.bicCode = bicCode;
        this.partyType = partyType;
        this.riskRating = riskRating;
        this.status = status;
        this.updatedAtUtc = now;
    }
}
