package com.enterprise.tfx.audit.infrastructure;

import com.enterprise.tfx.audit.domain.AuditEventEntity;
import com.enterprise.tfx.common.observability.AuditEventPublisher;
import com.enterprise.tfx.common.observability.AuditEventRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
@Primary
public class DatabaseAuditEventPublisher implements AuditEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(DatabaseAuditEventPublisher.class);

    private final AuditEventJpaRepository auditEventJpaRepository;

    public DatabaseAuditEventPublisher(AuditEventJpaRepository auditEventJpaRepository) {
        this.auditEventJpaRepository = auditEventJpaRepository;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void publish(AuditEventRecord event) {
        AuditEventEntity entity = new AuditEventEntity(
                event.eventId(),
                event.occurredAtUtc(),
                event.actorId(),
                event.actorRole(),
                event.action(),
                event.resourceType(),
                event.resourceId(),
                event.outcome().name(),
                event.traceId(),
                event.redactedDiff()
        );
        auditEventJpaRepository.save(entity);
        log.info(
                "auditEventPersisted eventId={} action={} resourceType={} resourceId={} outcome={} traceId={}",
                event.eventId(),
                event.action(),
                event.resourceType(),
                event.resourceId(),
                event.outcome(),
                event.traceId()
        );
    }
}
