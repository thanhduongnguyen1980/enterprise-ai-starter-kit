package com.enterprise.tfx.referencedata.infrastructure.impl;

import com.enterprise.tfx.referencedata.domain.HolidayCalendarEntity;
import com.enterprise.tfx.referencedata.domain.ReferenceDataStatus;
import com.enterprise.tfx.referencedata.infrastructure.HolidayCalendarRepositoryCustom;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(readOnly = true)
public class HolidayCalendarRepositoryImpl implements HolidayCalendarRepositoryCustom {

    private final EntityManager entityManager;

    public HolidayCalendarRepositoryImpl(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public List<HolidayCalendarEntity> searchHolidays(
            String currencyCode,
            LocalDate fromDate,
            LocalDate toDate,
            ReferenceDataStatus status
    ) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<HolidayCalendarEntity> query = cb.createQuery(HolidayCalendarEntity.class);
        Root<HolidayCalendarEntity> root = query.from(HolidayCalendarEntity.class);

        List<Predicate> predicates = new ArrayList<>();

        if (currencyCode != null && !currencyCode.isBlank()) {
            predicates.add(cb.equal(root.get("currencyCode"), currencyCode));
        }
        if (fromDate != null) {
            predicates.add(cb.greaterThanOrEqualTo(root.get("holidayDate"), fromDate));
        }
        if (toDate != null) {
            predicates.add(cb.lessThanOrEqualTo(root.get("holidayDate"), toDate));
        }
        if (status != null) {
            predicates.add(cb.equal(root.get("status"), status));
        }

        query.where(predicates.toArray(new Predicate[0]));
        query.orderBy(cb.asc(root.get("holidayDate")), cb.asc(root.get("currencyCode")));

        TypedQuery<HolidayCalendarEntity> typedQuery = entityManager.createQuery(query);
        return typedQuery.getResultList();
    }
}