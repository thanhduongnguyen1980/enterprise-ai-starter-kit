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

public interface HolidayCalendarRepository extends JpaRepository<HolidayCalendarEntity, UUID>, HolidayCalendarRepositoryCustom {

    boolean existsByCurrencyCodeAndHolidayDate(String currencyCode, LocalDate holidayDate);

    boolean existsByCurrencyCodeAndHolidayDateAndHolidayIdNot(
            String currencyCode,
            LocalDate holidayDate,
            UUID holidayId
    );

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
