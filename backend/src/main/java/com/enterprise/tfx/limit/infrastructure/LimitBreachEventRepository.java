package com.enterprise.tfx.limit.infrastructure;

import com.enterprise.tfx.limit.domain.LimitBreachEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Repository for LimitBreachEventEntity (append-only audit trail).
 */
@Repository
public interface LimitBreachEventRepository extends JpaRepository<LimitBreachEventEntity, UUID> {

    /**
     * Find breach events for a counterparty ordered by occurrence time (newest first).
     */
    List<LimitBreachEventEntity> findByCounterpartyIdOrderByOccurredAtUtcDesc(UUID counterpartyId);
}