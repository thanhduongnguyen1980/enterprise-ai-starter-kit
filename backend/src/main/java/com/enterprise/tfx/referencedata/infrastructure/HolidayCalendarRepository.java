package com.enterprise.tfx.referencedata.infrastructure;

import com.enterprise.tfx.referencedata.domain.HolidayCalendarEntity;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HolidayCalendarRepository extends JpaRepository<HolidayCalendarEntity, UUID> {

    List<HolidayCalendarEntity> findAllByOrderByHolidayDateAscCurrencyCodeAsc();

    List<HolidayCalendarEntity> findByCurrencyCodeOrderByHolidayDateAsc(String currencyCode);

    @Query("""
            SELECT h
            FROM HolidayCalendarEntity h
            WHERE (:currencyCode IS NULL OR h.currencyCode = :currencyCode)
              AND (:fromDate IS NULL OR h.holidayDate >= :fromDate)
              AND (:toDate IS NULL OR h.holidayDate <= :toDate)
            ORDER BY h.holidayDate ASC, h.currencyCode ASC
            """)
    List<HolidayCalendarEntity> searchHolidays(
            @Param("currencyCode") String currencyCode,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Query("""
            SELECT h.holidayDate
            FROM HolidayCalendarEntity h
            WHERE h.currencyCode = :currencyCode
            """)
    Set<LocalDate> findHolidayDatesByCurrencyCode(@Param("currencyCode") String currencyCode);
}
