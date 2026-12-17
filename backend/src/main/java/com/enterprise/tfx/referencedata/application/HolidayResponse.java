package com.enterprise.tfx.referencedata.application;

import com.enterprise.tfx.referencedata.domain.HolidayCalendarEntity;
import java.time.LocalDate;
import java.util.UUID;

public record HolidayResponse(
        UUID holidayId,
        String currencyCode,
        String calendarCode,
        LocalDate holidayDate,
        String holidayName,
        String status,
        long version
) {
    public static HolidayResponse from(HolidayCalendarEntity entity) {
        return new HolidayResponse(
                entity.getHolidayId(),
                entity.getCurrencyCode(),
                entity.getCalendarCode(),
                entity.getHolidayDate(),
                entity.getHolidayName(),
                entity.getStatus().name(),
                entity.getVersion() == null ? 0L : entity.getVersion()
        );
    }
}
