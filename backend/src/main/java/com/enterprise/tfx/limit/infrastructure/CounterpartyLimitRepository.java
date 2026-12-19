package com.enterprise.tfx.limit.infrastructure;

import com.enterprise.tfx.limit.domain.CounterpartyLimitEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.springframework.data.jpa.repository.LockModeType.PESSIMISTIC_WRITE;

/**
 * Repository for CounterpartyLimitEntity with pessimistic locking support
 * for fail-closed pre-trade limit checks.
 */
@Repository
public interface CounterpartyLimitRepository extends JpaRepository<CounterpartyLimitEntity, UUID> {

    /**
     * Find active limits for a counterparty ordered by tier (most specific first).
     */
    List<CounterpartyLimitEntity> findByCounterpartyIdAndStatusOrderByTierAsc(
            UUID counterpartyId, CounterpartyLimitEntity.LimitStatus status
    );

    /**
     * Find active limit for a counterparty with pessimistic write lock.
     * Used for fail-closed limit checking during reserve/consume/release operations.
     */
    @Lock(PESSIMISTIC_WRITE)
    @Query("SELECT cl FROM CounterpartyLimitEntity cl WHERE cl.counterpartyId = :counterpartyId AND cl.status = :status ORDER BY cl.tier ASC")
    List<CounterpartyLimitEntity> findActiveLimitsWithLock(@Param("counterpartyId") UUID counterpartyId, @Param("status") CounterpartyLimitEntity.LimitStatus status);

    /**
     * Check if counterparty has any active limits.
     */
    boolean existsByCounterpartyIdAndStatus(UUID counterpartyId, CounterpartyLimitEntity.LimitStatus status);
}