package com.enterprise.tfx.audit;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/**
 * Package-private append-only repository exposing INSERT and SELECT operations only (zero delete/update methods).
 */
interface AuditEventJpaRepository extends Repository<AuditEventEntity, UUID> {

    AuditEventEntity save(AuditEventEntity event);

    Optional<AuditEventEntity> findById(UUID eventId);
}
