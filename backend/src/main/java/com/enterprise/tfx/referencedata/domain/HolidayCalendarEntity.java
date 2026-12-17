package com.enterprise.tfx.referencedata.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "holiday_calendars")
public class HolidayCalendarEntity implements Persistable<UUID> {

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

    @Column(name = "created_at_utc", nullable = false, updatable = false)
    private Instant createdAtUtc;

    @Transient
    private boolean newEntity = true;

    protected HolidayCalendarEntity() {
        this.newEntity = false;
    }

    public HolidayCalendarEntity(
            UUID holidayId,
            String currencyCode,
            String calendarCode,
            LocalDate holidayDate,
            String holidayName,
            Instant createdAtUtc
    ) {
        this.holidayId = holidayId;
        this.currencyCode = currencyCode;
        this.calendarCode = calendarCode;
        this.holidayDate = holidayDate;
        this.holidayName = holidayName;
        this.createdAtUtc = createdAtUtc;
        this.newEntity = true;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.newEntity = false;
    }

    @Override
    public UUID getId() {
        return holidayId;
    }

    @Override
    public boolean isNew() {
        return newEntity;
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
}
