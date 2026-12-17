package com.enterprise.tfx.referencedata.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "holiday_calendars")
public class HolidayCalendarEntity {

    @Id
    @Column(name = "holiday_id", nullable = false, updatable = false)
    private UUID holidayId;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "calendar_code", nullable = false, length = 16)
    private String calendarCode;

    @Column(name = "holiday_date", nullable = false)
    private LocalDate holidayDate;

    @Column(name = "holiday_name", nullable = false, length = 128)
    private String holidayName;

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

    protected HolidayCalendarEntity() {
    }

    public HolidayCalendarEntity(
            UUID holidayId,
            String currencyCode,
            String calendarCode,
            LocalDate holidayDate,
            String holidayName,
            Instant createdAtUtc
    ) {
        this(holidayId, currencyCode, calendarCode, holidayDate, holidayName, ReferenceDataStatus.ACTIVE, createdAtUtc);
    }

    public HolidayCalendarEntity(
            UUID holidayId,
            String currencyCode,
            String calendarCode,
            LocalDate holidayDate,
            String holidayName,
            ReferenceDataStatus status,
            Instant now
    ) {
        this.holidayId = holidayId;
        this.currencyCode = currencyCode;
        this.calendarCode = calendarCode;
        this.holidayDate = holidayDate;
        this.holidayName = holidayName;
        this.status = status;
        this.version = null;
        this.createdAtUtc = now;
        this.updatedAtUtc = now;
    }

    public UUID getHolidayId() {
        return holidayId;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public String getCalendarCode() {
        return calendarCode;
    }

    public LocalDate getHolidayDate() {
        return holidayDate;
    }

    public String getHolidayName() {
        return holidayName;
    }

    public Instant getCreatedAtUtc() {
        return createdAtUtc;
    }

    public ReferenceDataStatus getStatus() {
        return status;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getUpdatedAtUtc() {
        return updatedAtUtc;
    }

    public void update(
            String calendarCode,
            LocalDate holidayDate,
            String holidayName,
            ReferenceDataStatus status,
            Instant now
    ) {
        this.calendarCode = calendarCode;
        this.holidayDate = holidayDate;
        this.holidayName = holidayName;
        this.status = status;
        this.updatedAtUtc = now;
    }
}
