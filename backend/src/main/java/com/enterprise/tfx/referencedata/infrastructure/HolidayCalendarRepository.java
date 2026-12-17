package com.enterprise.tfx.referencedata.infrastructure;

import com.enterprise.tfx.referencedata.domain.HolidayCalendarEntity;
import com.enterprise.tfx.referencedata.domain.ReferenceDataStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HolidayCalendarRepository extends JpaRepository<HolidayCalendarEntity, UUID> {

    boolean existsByCurrencyCodeAndHolidayDate(String currencyCode, LocalDate holidayDate);

    boolean existsByCurrencyCodeAndHolidayDateAndHolidayIdNot(
            String currencyCode,
            LocalDate holidayDate,
            UUID holidayId
    );

    @Query("""
            SELECT h
            FROM HolidayCalendarEntity h
            WHERE (:currencyCode IS NULL OR h.currencyCode = :currencyCode)
              AND (:fromDate IS NULL OR h.holidayDate >= :fromDate)
              AND (:toDate IS NULL OR h.holidayDate <= :toDate)
              AND (:status IS NULL OR h.status = :status)
            ORDER BY h.holidayDate ASC, h.currencyCode ASC
            """)
    List<HolidayCalendarEntity> searchHolidays(
            @Param("currencyCode") String currencyCode,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            @Param("status") ReferenceDataStatus status
    );

    default List<HolidayCalendarEntity> searchHolidays(String currencyCode, LocalDate fromDate, LocalDate toDate) {
        return searchHolidays(currencyCode, fromDate, toDate, ReferenceDataStatus.ACTIVE);
    }

    @Query("""
            SELECT h.holidayDate
            FROM HolidayCalendarEntity h
            WHERE h.currencyCode = :currencyCode
              AND h.status = :status
            """)
    Set<LocalDate> findHolidayDatesByCurrencyCodeAndStatus(
            @Param("currencyCode") String currencyCode,
            @Param("status") ReferenceDataStatus status
    );

    default Set<LocalDate> findHolidayDatesByCurrencyCode(String currencyCode) {
        return findHolidayDatesByCurrencyCodeAndStatus(currencyCode, ReferenceDataStatus.ACTIVE);
    }
}
