package com.enterprise.tfx.audit;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

/**
 * Package-private read-only Criteria query adapter for {@code audit_events}.
 * Uses strictly typed predicates (safe for PostgreSQL null filters) and exposes zero update/delete operations.
 */
@Repository
class AuditEventQueryRepository {

    private final EntityManager entityManager;

    AuditEventQueryRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    Page<AuditEventEntity> search(
            String resourceType,
            String resourceId,
            String actorId,
            String traceId,
            Instant fromUtc,
            Instant toUtc,
            Pageable pageable
    ) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();

        CriteriaQuery<AuditEventEntity> dataQuery = cb.createQuery(AuditEventEntity.class);
        Root<AuditEventEntity> root = dataQuery.from(AuditEventEntity.class);
        List<Predicate> dataPredicates = buildPredicates(
                cb, root, resourceType, resourceId, actorId, traceId, fromUtc, toUtc
        );
        dataQuery.where(dataPredicates.toArray(Predicate[]::new));
        dataQuery.orderBy(cb.desc(root.get("occurredAtUtc")), cb.desc(root.get("eventId")));

        TypedQuery<AuditEventEntity> typedQuery = entityManager.createQuery(dataQuery);
        typedQuery.setFirstResult((int) pageable.getOffset());
        typedQuery.setMaxResults(pageable.getPageSize());
        List<AuditEventEntity> items = typedQuery.getResultList();

        CriteriaQuery<Long> countQuery = cb.createQuery(Long.class);
        Root<AuditEventEntity> countRoot = countQuery.from(AuditEventEntity.class);
        List<Predicate> countPredicates = buildPredicates(
                cb, countRoot, resourceType, resourceId, actorId, traceId, fromUtc, toUtc
        );
        countQuery.select(cb.count(countRoot));
        countQuery.where(countPredicates.toArray(Predicate[]::new));
        long total = entityManager.createQuery(countQuery).getSingleResult();

        return new PageImpl<>(items, pageable, total);
    }

    private List<Predicate> buildPredicates(
            CriteriaBuilder cb,
            Root<AuditEventEntity> root,
            String resourceType,
            String resourceId,
            String actorId,
            String traceId,
            Instant fromUtc,
            Instant toUtc
    ) {
        List<Predicate> predicates = new ArrayList<>();
        if (resourceType != null && !resourceType.isBlank()) {
            predicates.add(cb.equal(root.get("resourceType"), resourceType.trim()));
        }
        if (resourceId != null && !resourceId.isBlank()) {
            predicates.add(cb.equal(root.get("resourceId"), resourceId.trim()));
        }
        if (actorId != null && !actorId.isBlank()) {
            predicates.add(cb.equal(root.get("actorId"), actorId.trim()));
        }
        if (traceId != null && !traceId.isBlank()) {
            predicates.add(cb.equal(root.get("traceId"), traceId.trim()));
        }
        if (fromUtc != null) {
            predicates.add(cb.greaterThanOrEqualTo(root.get("occurredAtUtc"), fromUtc));
        }
        if (toUtc != null) {
            predicates.add(cb.lessThanOrEqualTo(root.get("occurredAtUtc"), toUtc));
        }
        return predicates;
    }
}
