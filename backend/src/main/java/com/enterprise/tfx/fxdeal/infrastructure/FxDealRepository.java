package com.enterprise.tfx.fxdeal.infrastructure;

import com.enterprise.tfx.fxdeal.domain.FxDealEntity;
import com.enterprise.tfx.fxdeal.domain.TradeLifecycleStatus;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FxDealRepository extends JpaRepository<FxDealEntity, UUID> {

    @Query(value = "SELECT nextval('fx_deal_ref_seq')", nativeQuery = true)
    long nextDealRefSequence();

    @Query("""
            SELECT COUNT(d) FROM FxDealEntity d
            WHERE d.status = :status
              AND d.deskId IN :deskIds
              AND d.createdBy <> :actorId
              AND (d.updatedBy IS NULL OR d.updatedBy <> :actorId)
            """)
    long countEligiblePendingApprovals(
            @Param("status") TradeLifecycleStatus status,
            @Param("deskIds") Collection<UUID> deskIds,
            @Param("actorId") UUID actorId
    );

    @Query("""
            SELECT d FROM FxDealEntity d
            WHERE d.status = :status
              AND d.deskId IN :deskIds
              AND d.createdBy <> :actorId
              AND (d.updatedBy IS NULL OR d.updatedBy <> :actorId)
            ORDER BY d.createdAtUtc DESC, d.dealRef DESC
            """)
    List<FxDealEntity> findEligiblePendingApprovals(
            @Param("status") TradeLifecycleStatus status,
            @Param("deskIds") Collection<UUID> deskIds,
            @Param("actorId") UUID actorId,
            Pageable pageable
    );
}
