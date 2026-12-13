package com.enterprise.tfx.audit.infrastructure;

import com.enterprise.tfx.audit.domain.AuditEventEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/**
 * Append-only repository exposing INSERT and SELECT operations only (zero delete/update methods).
 */
public interface AuditEventJpaRepository extends Repository<AuditEventEntity, UUID> {

    AuditEventEntity save(AuditEventEntity event);

    Optional<AuditEventEntity> findById(UUID eventId);
}
