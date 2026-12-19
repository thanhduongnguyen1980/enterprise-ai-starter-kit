package com.enterprise.tfx.referencedata.infrastructure;

import com.enterprise.tfx.referencedata.domain.ReferenceDataStatus;
import java.time.LocalDate;
import java.util.List;

public interface HolidayCalendarRepositoryCustom {

    List<com.enterprise.tfx.referencedata.domain.HolidayCalendarEntity> searchHolidays(
            String currencyCode,
            LocalDate fromDate,
            LocalDate toDate,
            ReferenceDataStatus status
    );

    default List<com.enterprise.tfx.referencedata.domain.HolidayCalendarEntity> searchHolidays(
            String currencyCode,
            LocalDate fromDate,
            LocalDate toDate
    ) {
        return searchHolidays(currencyCode, fromDate, toDate, ReferenceDataStatus.ACTIVE);
    }
}