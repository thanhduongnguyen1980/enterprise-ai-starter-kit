package com.enterprise.tfx.referencedata.infrastructure.impl;

import com.enterprise.tfx.referencedata.domain.CounterpartyEntity;
import com.enterprise.tfx.referencedata.domain.ReferenceDataStatus;
import com.enterprise.tfx.referencedata.infrastructure.CounterpartyRepositoryCustom;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(readOnly = true)
public class CounterpartyRepositoryImpl implements CounterpartyRepositoryCustom {

    private final EntityManager entityManager;

    public CounterpartyRepositoryImpl(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public Page<CounterpartyEntity> searchByOptionalStatusAndPattern(
            ReferenceDataStatus status,
            String pattern,
            Pageable pageable
    ) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();

        // Count query
        CriteriaQuery<Long> countQuery = cb.createQuery(Long.class);
        Root<CounterpartyEntity> countRoot = countQuery.from(CounterpartyEntity.class);
        List<Predicate> countPredicates = buildPredicates(cb, countRoot, status, pattern);
        countQuery.select(cb.count(countRoot)).where(countPredicates.toArray(new Predicate[0]));
        Long total = entityManager.createQuery(countQuery).getSingleResult();

        // Data query
        CriteriaQuery<CounterpartyEntity> dataQuery = cb.createQuery(CounterpartyEntity.class);
        Root<CounterpartyEntity> dataRoot = dataQuery.from(CounterpartyEntity.class);
        List<Predicate> dataPredicates = buildPredicates(cb, dataRoot, status, pattern);
        dataQuery.select(dataRoot).where(dataPredicates.toArray(new Predicate[0]));
        dataQuery.orderBy(cb.asc(dataRoot.get("code")));

        TypedQuery<CounterpartyEntity> typedQuery = entityManager.createQuery(dataQuery);
        typedQuery.setFirstResult((int) pageable.getOffset());
        typedQuery.setMaxResults(pageable.getPageSize());

        List<CounterpartyEntity> content = typedQuery.getResultList();
        return new PageImpl<>(content, pageable, total);
    }

    private List<Predicate> buildPredicates(
            CriteriaBuilder cb,
            Root<CounterpartyEntity> root,
            ReferenceDataStatus status,
            String pattern
    ) {
        List<Predicate> predicates = new ArrayList<>();

        if (status != null) {
            predicates.add(cb.equal(root.get("status"), status));
        }

        if (pattern != null && !pattern.isBlank()) {
            Predicate codeLike = cb.like(cb.lower(root.get("code")), pattern, '\\');
            Predicate nameLike = cb.like(cb.lower(root.get("legalName")), pattern, '\\');
            predicates.add(cb.or(codeLike, nameLike));
        }

        return predicates;
    }
}