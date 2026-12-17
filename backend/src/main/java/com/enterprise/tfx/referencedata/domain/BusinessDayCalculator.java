package com.enterprise.tfx.referencedata.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Pure domain calculator for FX settlement business days, spot dates (T+2, T+1 exceptions such as USD/CAD, T+0),
 * joint multi-currency holiday calendars, and standard roll conventions (FOLLOWING, MODIFIED_FOLLOWING,
 * PRECEDING, MODIFIED_PRECEDING).
 */
public final class BusinessDayCalculator {

    private static final int MAX_ROLL_SEARCH_DAYS = 366;

    public boolean isWeekend(LocalDate date) {
        Objects.requireNonNull(date, "date must not be null");
        DayOfWeek day = date.getDayOfWeek();
        return day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY;
    }

    public boolean isBusinessDay(LocalDate date, Set<LocalDate> holidays) {
        Objects.requireNonNull(date, "date must not be null");
        if (isWeekend(date)) {
            return false;
        }
        return holidays == null || !holidays.contains(date);
    }

    public boolean isJointBusinessDay(
            LocalDate date,
            Set<LocalDate> baseCurrencyHolidays,
            Set<LocalDate> quoteCurrencyHolidays
    ) {
        return isBusinessDay(date, baseCurrencyHolidays) && isBusinessDay(date, quoteCurrencyHolidays);
    }

    /**
     * Adjusts {@code date} to a good business day according to {@code convention}.
     * If {@code date} is already a business day, returns {@code date} unchanged.
     */
    public LocalDate adjust(LocalDate date, RollConvention convention, Set<LocalDate> holidays) {
        Objects.requireNonNull(date, "date must not be null");
        Objects.requireNonNull(convention, "convention must not be null");
        if (isBusinessDay(date, holidays)) {
            return date;
        }
        return switch (convention) {
            case FOLLOWING -> nextBusinessDay(date, holidays);
            case PRECEDING -> previousBusinessDay(date, holidays);
            case MODIFIED_FOLLOWING -> {
                LocalDate forward = nextBusinessDay(date, holidays);
                yield forward.getMonth() == date.getMonth()
                        ? forward
                        : previousBusinessDay(date, holidays);
            }
            case MODIFIED_PRECEDING -> {
                LocalDate backward = previousBusinessDay(date, holidays);
                yield backward.getMonth() == date.getMonth()
                        ? backward
                        : nextBusinessDay(date, holidays);
            }
        };
    }

    /**
     * Adds (or subtracts when negative) {@code businessDays} good business days from {@code startDate}.
     * For {@code businessDays == 0}, rolls forward ({@link RollConvention#FOLLOWING}) if {@code startDate}
     * falls on a weekend or holiday.
     */
    public LocalDate addBusinessDays(LocalDate startDate, int businessDays, Set<LocalDate> holidays) {
        Objects.requireNonNull(startDate, "startDate must not be null");
        if (businessDays == 0) {
            return adjust(startDate, RollConvention.FOLLOWING, holidays);
        }
        int step = businessDays > 0 ? 1 : -1;
        int remaining = Math.abs(businessDays);
        LocalDate cursor = startDate;
        int safetyCounter = 0;

        while (remaining > 0) {
            cursor = cursor.plusDays(step);
            if (++safetyCounter > MAX_ROLL_SEARCH_DAYS * Math.max(1, Math.abs(businessDays))) {
                throw new IllegalStateException("Holiday calendar contains no valid business day within bounds.");
            }
            if (isBusinessDay(cursor, holidays)) {
                remaining--;
            }
        }
        return cursor;
    }

    /**
     * Calculates the FX Spot value date for a currency pair by advancing {@code spotLagDays}
     * joint business days (typically T+2, or T+1 for pairs like USD/CAD, or T+0 for value-today)
     * across both currencies' settlement holiday calendars.
     */
    public LocalDate calculateSpotDate(
            LocalDate tradeDate,
            int spotLagDays,
            Set<LocalDate> baseCurrencyHolidays,
            Set<LocalDate> quoteCurrencyHolidays
    ) {
        Objects.requireNonNull(tradeDate, "tradeDate must not be null");
        if (spotLagDays < 0) {
            throw new IllegalArgumentException("spotLagDays must be >= 0");
        }
        Set<LocalDate> jointHolidays = unionHolidays(baseCurrencyHolidays, quoteCurrencyHolidays);
        return addBusinessDays(tradeDate, spotLagDays, jointHolidays);
    }

    /**
     * Validates that a proposed FX Spot value date is on or after {@code tradeDate}
     * and is a good business day for BOTH base and quote currencies (BR-FX-03).
     */
    public boolean isValidValueDate(
            LocalDate tradeDate,
            LocalDate valueDate,
            Set<LocalDate> baseCurrencyHolidays,
            Set<LocalDate> quoteCurrencyHolidays
    ) {
        Objects.requireNonNull(tradeDate, "tradeDate must not be null");
        Objects.requireNonNull(valueDate, "valueDate must not be null");
        if (valueDate.isBefore(tradeDate)) {
            return false;
        }
        return isJointBusinessDay(valueDate, baseCurrencyHolidays, quoteCurrencyHolidays);
    }

    public Set<LocalDate> unionHolidays(Set<LocalDate> first, Set<LocalDate> second) {
        Set<LocalDate> combined = new HashSet<>();
        if (first != null) {
            combined.addAll(first);
        }
        if (second != null) {
            combined.addAll(second);
        }
        return Set.copyOf(combined);
    }

    private LocalDate nextBusinessDay(LocalDate date, Set<LocalDate> holidays) {
        LocalDate cursor = date.plusDays(1);
        for (int i = 0; i < MAX_ROLL_SEARCH_DAYS; i++) {
            if (isBusinessDay(cursor, holidays)) {
                return cursor;
            }
            cursor = cursor.plusDays(1);
        }
        throw new IllegalStateException("No business day found within " + MAX_ROLL_SEARCH_DAYS + " days after " + date);
    }

    private LocalDate previousBusinessDay(LocalDate date, Set<LocalDate> holidays) {
        LocalDate cursor = date.minusDays(1);
        for (int i = 0; i < MAX_ROLL_SEARCH_DAYS; i++) {
            if (isBusinessDay(cursor, holidays)) {
                return cursor;
            }
            cursor = cursor.minusDays(1);
        }
        throw new IllegalStateException("No business day found within " + MAX_ROLL_SEARCH_DAYS + " days before " + date);
    }
}
