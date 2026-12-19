package com.enterprise.tfx.limit.infrastructure;

import com.enterprise.tfx.limit.domain.LimitBreachEventEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.UUID;

/**
 * Repository for LimitBreachEventEntity (append-only audit trail).
 */
@Repository
public interface LimitBreachEventRepository
        extends JpaRepository<LimitBreachEventEntity, UUID>, JpaSpecificationExecutor<LimitBreachEventEntity> {

    /**
     * Find breach events for a counterparty ordered by occurrence time (newest first, paginated).
     */
    Page<LimitBreachEventEntity> findByCounterpartyIdOrderByOccurredAtUtcDesc(UUID counterpartyId, Pageable pageable);
}