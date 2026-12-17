package com.enterprise.tfx.referencedata.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

@Entity
@Table(name = "currencies")
public class CurrencyEntity {

    @Id
    @Column(name = "code", nullable = false, updatable = false, length = 3)
    private String code;

    @Column(name = "name", nullable = false, length = 64)
    private String name;

    @Column(name = "decimal_scale", nullable = false)
    private int decimalScale;

    @Column(name = "default_calendar_code", nullable = false, length = 16)
    private String defaultCalendarCode;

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

    protected CurrencyEntity() {
    }

    public CurrencyEntity(
            String code,
            String name,
            int decimalScale,
            String defaultCalendarCode,
            ReferenceDataStatus status,
            Instant now
    ) {
        this.code = code;
        this.name = name;
        this.decimalScale = decimalScale;
        this.defaultCalendarCode = defaultCalendarCode;
        this.status = status;
        this.version = null;
        this.createdAtUtc = now;
        this.updatedAtUtc = now;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public int getDecimalScale() {
        return decimalScale;
    }

    public String getDefaultCalendarCode() {
        return defaultCalendarCode;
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

    public void update(String name, int decimalScale, String defaultCalendarCode, ReferenceDataStatus status, Instant now) {
        this.name = name;
        this.decimalScale = decimalScale;
        this.defaultCalendarCode = defaultCalendarCode;
        this.status = status;
        this.updatedAtUtc = now;
    }
}
