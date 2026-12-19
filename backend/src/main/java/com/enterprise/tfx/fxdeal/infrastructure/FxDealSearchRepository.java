package com.enterprise.tfx.fxdeal.infrastructure;

import com.enterprise.tfx.fxdeal.domain.FxDealEntity;
import com.enterprise.tfx.fxdeal.domain.TradeLifecycleStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

/**
 * Dynamic Criteria API blotter search repository enforcing Desk-level scoping at the SQL predicate layer.
 */
@Repository
public class FxDealSearchRepository {

    private final EntityManager entityManager;

    public FxDealSearchRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public Page<FxDealEntity> search(
            Set<UUID> allowedDeskIds,
            TradeLifecycleStatus status,
            String currencyPair,
            UUID counterpartyId,
            UUID bookId,
            LocalDate tradeDateFrom,
            LocalDate tradeDateTo,
            Pageable pageable
    ) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();

        CriteriaQuery<FxDealEntity> dataQuery = cb.createQuery(FxDealEntity.class);
        Root<FxDealEntity> root = dataQuery.from(FxDealEntity.class);
        List<Predicate> predicates = buildPredicates(
                cb, root, allowedDeskIds, status, currencyPair, counterpartyId, bookId, tradeDateFrom, tradeDateTo
        );
        dataQuery.where(predicates.toArray(Predicate[]::new));
        dataQuery.orderBy(cb.desc(root.get("createdAtUtc")), cb.desc(root.get("dealRef")));

        TypedQuery<FxDealEntity> typedQuery = entityManager.createQuery(dataQuery);
        typedQuery.setFirstResult((int) pageable.getOffset());
        typedQuery.setMaxResults(pageable.getPageSize());
        List<FxDealEntity> items = typedQuery.getResultList();

        CriteriaQuery<Long> countQuery = cb.createQuery(Long.class);
        Root<FxDealEntity> countRoot = countQuery.from(FxDealEntity.class);
        List<Predicate> countPredicates = buildPredicates(
                cb, countRoot, allowedDeskIds, status, currencyPair, counterpartyId, bookId, tradeDateFrom, tradeDateTo
        );
        countQuery.select(cb.count(countRoot)).where(countPredicates.toArray(Predicate[]::new));
        long total = entityManager.createQuery(countQuery).getSingleResult();

        return new PageImpl<>(items, pageable, total);
    }

    private static List<Predicate> buildPredicates(
            CriteriaBuilder cb,
            Root<FxDealEntity> root,
            Set<UUID> allowedDeskIds,
            TradeLifecycleStatus status,
            String currencyPair,
            UUID counterpartyId,
            UUID bookId,
            LocalDate tradeDateFrom,
            LocalDate tradeDateTo
    ) {
        List<Predicate> predicates = new ArrayList<>();
        if (allowedDeskIds != null) {
            predicates.add(root.get("deskId").in(allowedDeskIds));
        }
        if (status != null) {
            predicates.add(cb.equal(root.get("status"), status));
        }
        if (currencyPair != null && !currencyPair.isBlank()) {
            predicates.add(cb.equal(root.get("currencyPair"), currencyPair.trim().toUpperCase(java.util.Locale.ROOT)));
        }
        if (counterpartyId != null) {
            predicates.add(cb.equal(root.get("counterpartyId"), counterpartyId));
        }
        if (bookId != null) {
            predicates.add(cb.equal(root.get("bookId"), bookId));
        }
        if (tradeDateFrom != null) {
            predicates.add(cb.greaterThanOrEqualTo(root.get("tradeDate"), tradeDateFrom));
        }
        if (tradeDateTo != null) {
            predicates.add(cb.lessThanOrEqualTo(root.get("tradeDate"), tradeDateTo));
        }
        return predicates;
    }
}
