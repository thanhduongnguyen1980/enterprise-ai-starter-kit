package com.enterprise.tfx.limit.infrastructure;

import com.enterprise.tfx.limit.domain.CounterpartyLimitEntity;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

import static jakarta.persistence.LockModeType.PESSIMISTIC_WRITE;

/**
 * Repository for CounterpartyLimitEntity with pessimistic locking support
 * for fail-closed pre-trade limit checks.
 */
@Repository
public interface CounterpartyLimitRepository
        extends JpaRepository<CounterpartyLimitEntity, UUID>, JpaSpecificationExecutor<CounterpartyLimitEntity> {

    /**
     * Find active limits for a counterparty ordered by tier descending (most specific first: 5=Product .. 1=Global).
     */
    List<CounterpartyLimitEntity> findByCounterpartyIdAndStatusOrderByTierDesc(
            UUID counterpartyId, CounterpartyLimitEntity.LimitStatus status
    );

    /**
     * Find active limits for a counterparty with pessimistic write lock (most specific tier first).
     * Used for fail-closed limit checking during reserve/consume/release operations.
     */
    @Lock(PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
    @Query("SELECT cl FROM CounterpartyLimitEntity cl WHERE cl.counterpartyId = :counterpartyId AND cl.status = :status ORDER BY cl.tier DESC, cl.limitId ASC")
    List<CounterpartyLimitEntity> findActiveLimitsWithLock(@Param("counterpartyId") UUID counterpartyId, @Param("status") CounterpartyLimitEntity.LimitStatus status);

    /**
     * Check if counterparty has any active limits.
     */
    boolean existsByCounterpartyIdAndStatus(UUID counterpartyId, CounterpartyLimitEntity.LimitStatus status);

    boolean existsByCounterpartyIdAndTier(UUID counterpartyId, Integer tier);
}