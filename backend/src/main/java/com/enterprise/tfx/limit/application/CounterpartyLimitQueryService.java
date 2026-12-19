package com.enterprise.tfx.limit.application;

import com.enterprise.tfx.common.api.PageResponse;
import com.enterprise.tfx.common.api.ResourceNotFoundException;
import com.enterprise.tfx.limit.domain.CounterpartyLimitEntity;
import com.enterprise.tfx.limit.domain.CounterpartyLimitEntity.LimitStatus;
import com.enterprise.tfx.limit.domain.LimitBreachEventEntity;
import com.enterprise.tfx.limit.domain.LimitBreachEventEntity.BreachType;
import com.enterprise.tfx.limit.domain.LimitUtilizationEntity;
import com.enterprise.tfx.limit.domain.LimitUtilizationEntity.UtilizationStatus;
import com.enterprise.tfx.limit.infrastructure.CounterpartyLimitRepository;
import com.enterprise.tfx.limit.infrastructure.LimitBreachEventRepository;
import com.enterprise.tfx.limit.infrastructure.LimitUtilizationRepository;
import com.enterprise.tfx.limit.infrastructure.ReferenceDataAdapter;
import com.enterprise.tfx.referencedata.application.CounterpartySpec;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only query service for counterparty credit limits, active utilizations, and breach events.
 * Uses batch lookups (O(1) queries) to prevent N+1 calls across module boundaries (ADR-0001).
 */
@Service
@Transactional(readOnly = true)
public class CounterpartyLimitQueryService {

    private static final Set<UtilizationStatus> ACTIVE_UTILIZATION_STATUSES =
            EnumSet.of(UtilizationStatus.RESERVED, UtilizationStatus.CONSUMED);

    private final CounterpartyLimitRepository limitRepository;
    private final LimitUtilizationRepository utilizationRepository;
    private final LimitBreachEventRepository breachEventRepository;
    private final ReferenceDataAdapter referenceDataAdapter;

    public CounterpartyLimitQueryService(
            CounterpartyLimitRepository limitRepository,
            LimitUtilizationRepository utilizationRepository,
            LimitBreachEventRepository breachEventRepository,
            ReferenceDataAdapter referenceDataAdapter
    ) {
        this.limitRepository = limitRepository;
        this.utilizationRepository = utilizationRepository;
        this.breachEventRepository = breachEventRepository;
        this.referenceDataAdapter = referenceDataAdapter;
    }

    public PageResponse<CounterpartyLimitResponse> listLimits(
            UUID counterpartyId,
            LimitStatus status,
            Integer tier,
            int page,
            int size
    ) {
        Specification<CounterpartyLimitEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (counterpartyId != null) {
                predicates.add(cb.equal(root.get("counterpartyId"), counterpartyId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (tier != null) {
                predicates.add(cb.equal(root.get("tier"), tier));
            }
            return predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(Predicate[]::new));
        };

        PageRequest pageable = PageRequest.of(
                page, size, Sort.by(Sort.Order.desc("tier"), Sort.Order.asc("counterpartyId"), Sort.Order.asc("limitId"))
        );
        Page<CounterpartyLimitEntity> limitPage = limitRepository.findAll(spec, pageable);
        Set<UUID> cptyIds = limitPage.getContent().stream()
                .map(CounterpartyLimitEntity::getCounterpartyId)
                .collect(Collectors.toSet());

        Map<UUID, CounterpartySpec> cptySpecs = referenceDataAdapter.getCounterpartySpecsByIds(cptyIds);
        Map<UUID, UtilizationTotals> utilizationByCpty = aggregateActiveUtilizations(cptyIds);

        Page<CounterpartyLimitResponse> mapped = limitPage.map(entity -> {
            CounterpartySpec specInfo = cptySpecs.get(entity.getCounterpartyId());
            UtilizationTotals totals = utilizationByCpty.getOrDefault(
                    entity.getCounterpartyId(), UtilizationTotals.ZERO
            );
            return CounterpartyLimitResponse.from(
                    entity,
                    specInfo == null ? null : specInfo.code(),
                    specInfo == null ? null : specInfo.legalName(),
                    totals.reserved(),
                    totals.consumed()
            );
        });
        return PageResponse.from(mapped);
    }

    public CounterpartyLimitResponse getLimit(UUID limitId) {
        CounterpartyLimitEntity entity = limitRepository.findById(limitId)
                .orElseThrow(() -> new ResourceNotFoundException("Counterparty limit not found: " + limitId));
        return toLimitResponse(entity);
    }

    CounterpartyLimitResponse toLimitResponse(CounterpartyLimitEntity entity) {
        Set<UUID> ids = Set.of(entity.getCounterpartyId());
        CounterpartySpec specInfo = referenceDataAdapter.getCounterpartySpecsByIds(ids).get(entity.getCounterpartyId());
        UtilizationTotals totals = aggregateActiveUtilizations(ids)
                .getOrDefault(entity.getCounterpartyId(), UtilizationTotals.ZERO);
        return CounterpartyLimitResponse.from(
                entity,
                specInfo == null ? null : specInfo.code(),
                specInfo == null ? null : specInfo.legalName(),
                totals.reserved(),
                totals.consumed()
        );
    }

    public PageResponse<LimitUtilizationResponse> listUtilizations(
            UUID counterpartyId,
            UtilizationStatus status,
            int page,
            int size
    ) {
        Specification<LimitUtilizationEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (counterpartyId != null) {
                predicates.add(cb.equal(root.get("counterpartyId"), counterpartyId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(Predicate[]::new));
        };

        PageRequest pageable = PageRequest.of(
                page, size, Sort.by(Sort.Order.desc("updatedAtUtc"), Sort.Order.asc("utilizationId"))
        );
        Page<LimitUtilizationEntity> utilPage = utilizationRepository.findAll(spec, pageable);
        Set<UUID> cptyIds = utilPage.getContent().stream()
                .map(LimitUtilizationEntity::getCounterpartyId)
                .collect(Collectors.toSet());
        Map<UUID, CounterpartySpec> cptySpecs = referenceDataAdapter.getCounterpartySpecsByIds(cptyIds);

        Page<LimitUtilizationResponse> mapped = utilPage.map(entity -> {
            CounterpartySpec specInfo = cptySpecs.get(entity.getCounterpartyId());
            return LimitUtilizationResponse.from(
                    entity,
                    specInfo == null ? null : specInfo.code(),
                    specInfo == null ? null : specInfo.legalName()
            );
        });
        return PageResponse.from(mapped);
    }

    public PageResponse<LimitBreachEventResponse> listBreachEvents(
            UUID counterpartyId,
            BreachType breachType,
            int page,
            int size
    ) {
        Specification<LimitBreachEventEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (counterpartyId != null) {
                predicates.add(cb.equal(root.get("counterpartyId"), counterpartyId));
            }
            if (breachType != null) {
                predicates.add(cb.equal(root.get("breachType"), breachType));
            }
            return predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(Predicate[]::new));
        };

        PageRequest pageable = PageRequest.of(
                page, size, Sort.by(Sort.Order.desc("occurredAtUtc"), Sort.Order.desc("breachId"))
        );
        Page<LimitBreachEventEntity> breachPage = breachEventRepository.findAll(spec, pageable);
        Set<UUID> cptyIds = breachPage.getContent().stream()
                .map(LimitBreachEventEntity::getCounterpartyId)
                .collect(Collectors.toSet());
        Map<UUID, CounterpartySpec> cptySpecs = referenceDataAdapter.getCounterpartySpecsByIds(cptyIds);

        Page<LimitBreachEventResponse> mapped = breachPage.map(entity -> {
            CounterpartySpec specInfo = cptySpecs.get(entity.getCounterpartyId());
            return LimitBreachEventResponse.from(
                    entity,
                    specInfo == null ? null : specInfo.code(),
                    specInfo == null ? null : specInfo.legalName()
            );
        });
        return PageResponse.from(mapped);
    }

    private Map<UUID, UtilizationTotals> aggregateActiveUtilizations(Collection<UUID> counterpartyIds) {
        if (counterpartyIds == null || counterpartyIds.isEmpty()) {
            return Map.of();
        }
        List<LimitUtilizationEntity> activeRows = utilizationRepository
                .findByCounterpartyIdInAndStatusIn(counterpartyIds, ACTIVE_UTILIZATION_STATUSES);

        Map<UUID, UtilizationTotals> totals = new HashMap<>();
        for (LimitUtilizationEntity row : activeRows) {
            UtilizationTotals current = totals.getOrDefault(row.getCounterpartyId(), UtilizationTotals.ZERO);
            BigDecimal nextReserved = row.getStatus() == UtilizationStatus.RESERVED
                    ? current.reserved().add(row.getReservedAmountVnd())
                    : current.reserved();
            BigDecimal nextConsumed = row.getStatus() == UtilizationStatus.CONSUMED
                    ? current.consumed().add(row.getConsumedAmountVnd())
                    : current.consumed();
            totals.put(row.getCounterpartyId(), new UtilizationTotals(nextReserved, nextConsumed));
        }
        return totals;
    }

    private record UtilizationTotals(BigDecimal reserved, BigDecimal consumed) {
        static final UtilizationTotals ZERO = new UtilizationTotals(BigDecimal.ZERO, BigDecimal.ZERO);
    }
}
