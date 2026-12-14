package com.enterprise.tfx.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
class DatabaseAuditEventPublisher implements AuditEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(DatabaseAuditEventPublisher.class);

    private final AuditEventJpaRepository auditEventJpaRepository;

    DatabaseAuditEventPublisher(AuditEventJpaRepository auditEventJpaRepository) {
        this.auditEventJpaRepository = auditEventJpaRepository;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void publish(AuditEventRecord event) {
        persist(event);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void publishIndependent(AuditEventRecord event) {
        persist(event);
    }

    private void persist(AuditEventRecord event) {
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
