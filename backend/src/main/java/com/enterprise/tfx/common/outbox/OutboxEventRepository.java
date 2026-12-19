package com.enterprise.tfx.common.outbox;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutboxEventRepository extends JpaRepository<OutboxEventEntity, UUID> {

    @Query("""
            SELECT e
            FROM OutboxEventEntity e
            WHERE e.status = :status
              AND e.availableAtUtc <= :now
            ORDER BY e.availableAtUtc ASC, e.occurredAtUtc ASC
            """)
    List<OutboxEventEntity> findByStatusReady(
            @Param("status") OutboxStatus status,
            @Param("now") Instant now,
            Pageable pageable
    );

    default List<OutboxEventEntity> findPendingBatch(Instant now, Pageable pageable) {
        return findByStatusReady(OutboxStatus.PENDING, now, pageable);
    }

    @Query(
            value = """
                    SELECT *
                    FROM outbox_events
                    WHERE status = 'PENDING'
                      AND available_at_utc <= :nowUtc
                    ORDER BY available_at_utc ASC, occurred_at_utc ASC
                    LIMIT :batchSize
                    FOR UPDATE SKIP LOCKED
                    """,
            nativeQuery = true
    )
    List<OutboxEventEntity> claimPendingBatch(
            @Param("nowUtc") Instant nowUtc,
            @Param("batchSize") int batchSize
    );

    List<OutboxEventEntity> findByAggregateTypeAndAggregateIdOrderByOccurredAtUtcAsc(
            String aggregateType,
            UUID aggregateId
    );
}
