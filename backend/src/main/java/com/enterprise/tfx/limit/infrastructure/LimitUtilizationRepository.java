package com.enterprise.tfx.limit.infrastructure;

import com.enterprise.tfx.limit.domain.LimitUtilizationEntity;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static jakarta.persistence.LockModeType.PESSIMISTIC_WRITE;

/**
 * Repository for LimitUtilizationEntity with pessimistic locking support
 * for fail-closed pre-trade limit checks.
 */
@Repository
public interface LimitUtilizationRepository
        extends JpaRepository<LimitUtilizationEntity, UUID>, JpaSpecificationExecutor<LimitUtilizationEntity> {

    /**
     * Find utilization by deal ID with pessimistic write lock.
     */
    @Lock(PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
    @Query("SELECT lu FROM LimitUtilizationEntity lu WHERE lu.dealId = :dealId")
    Optional<LimitUtilizationEntity> findByDealIdWithLock(@Param("dealId") UUID dealId);

    /**
     * Find active utilizations for a counterparty (RESERVED + CONSUMED) in deterministic ID order to avoid deadlocks.
     */
    @Lock(PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
    @Query("SELECT lu FROM LimitUtilizationEntity lu WHERE lu.counterpartyId = :counterpartyId AND lu.status IN (:statuses) ORDER BY lu.utilizationId ASC")
    List<LimitUtilizationEntity> findActiveUtilizationsByCounterpartyWithLock(
            @Param("counterpartyId") UUID counterpartyId,
            @Param("statuses") List<LimitUtilizationEntity.UtilizationStatus> statuses
    );

    /**
     * Find utilization by deal ID without lock (for read-only access).
     */
    Optional<LimitUtilizationEntity> findByDealId(UUID dealId);

    List<LimitUtilizationEntity> findByCounterpartyIdInAndStatusIn(
            Collection<UUID> counterpartyIds,
            Collection<LimitUtilizationEntity.UtilizationStatus> statuses
    );
}