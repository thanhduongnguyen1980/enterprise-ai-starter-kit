package com.enterprise.tfx.limit.infrastructure;

import com.enterprise.tfx.limit.domain.LimitUtilizationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

import static org.springframework.data.jpa.repository.LockModeType.PESSIMISTIC_WRITE;

/**
 * Repository for LimitUtilizationEntity with pessimistic locking support
 * for fail-closed pre-trade limit checks.
 */
@Repository
public interface LimitUtilizationRepository extends JpaRepository<LimitUtilizationEntity, UUID> {

    /**
     * Find utilization by deal ID with pessimistic write lock.
     */
    @Lock(PESSIMISTIC_WRITE)
    Optional<LimitUtilizationEntity> findByDealIdWithLock(UUID dealId);

    /**
     * Find active utilizations for a counterparty (RESERVED + CONSUMED).
     */
    @Lock(PESSIMISTIC_WRITE)
    @Query("SELECT lu FROM LimitUtilizationEntity lu WHERE lu.counterpartyId = :counterpartyId AND lu.status IN (:statuses)")
    java.util.List<LimitUtilizationEntity> findActiveUtilizationsByCounterpartyWithLock(
            @Param("counterpartyId") UUID counterpartyId,
            @Param("statuses") java.util.List<LimitUtilizationEntity.UtilizationStatus> statuses
    );

    /**
     * Find utilization by deal ID without lock (for read-only access).
     */
    Optional<LimitUtilizationEntity> findByDealId(UUID dealId);
}