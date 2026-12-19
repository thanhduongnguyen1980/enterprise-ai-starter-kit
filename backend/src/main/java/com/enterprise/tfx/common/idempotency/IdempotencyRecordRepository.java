package com.enterprise.tfx.common.idempotency;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecordEntity, UUID> {

    Optional<IdempotencyRecordEntity> findByIdempotencyKeyAndEndpointAndActorId(
            String idempotencyKey,
            String endpoint,
            UUID actorId
    );

    @Modifying
    @Query(
            value = """
                    INSERT INTO idempotency_records (
                        idempotency_id,
                        idempotency_key,
                        endpoint,
                        actor_id,
                        request_sha256,
                        status,
                        created_at_utc,
                        expires_at_utc
                    )
                    VALUES (
                        :idempotencyId,
                        :idempotencyKey,
                        :endpoint,
                        :actorId,
                        :requestSha256,
                        'IN_PROGRESS',
                        :createdAtUtc,
                        :expiresAtUtc
                    )
                    ON CONFLICT (idempotency_key, endpoint, actor_id) DO NOTHING
                    """,
            nativeQuery = true
    )
    int tryInsertInProgress(
            @Param("idempotencyId") UUID idempotencyId,
            @Param("idempotencyKey") String idempotencyKey,
            @Param("endpoint") String endpoint,
            @Param("actorId") UUID actorId,
            @Param("requestSha256") String requestSha256,
            @Param("createdAtUtc") Instant createdAtUtc,
            @Param("expiresAtUtc") Instant expiresAtUtc
    );

    @Modifying
    @Query("""
            DELETE FROM IdempotencyRecordEntity r
            WHERE r.expiresAtUtc <= :cutoffUtc
            """)
    int deleteExpiredRecords(@Param("cutoffUtc") Instant cutoffUtc);

    @Modifying
    @Query(
            value = """
                    DELETE FROM idempotency_records
                    WHERE idempotency_id IN (
                        SELECT idempotency_id
                        FROM idempotency_records
                        WHERE expires_at_utc <= :cutoffUtc
                        ORDER BY expires_at_utc ASC
                        LIMIT :batchSize
                    )
                    """,
            nativeQuery = true
    )
    int deleteExpiredRecordsBatch(
            @Param("cutoffUtc") Instant cutoffUtc,
            @Param("batchSize") int batchSize
    );
}
