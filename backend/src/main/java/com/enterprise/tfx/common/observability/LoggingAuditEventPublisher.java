package com.enterprise.tfx.common.observability;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

// shortcut: Phase 0 fallback logs redacted audit events until Phase 1 V1__init_auth_and_audit.sql adds DB persistence.
@Component
@ConditionalOnMissingBean(AuditEventPublisher.class)
public class LoggingAuditEventPublisher implements AuditEventPublisher {

    private static final Logger log = LoggerFactory.getLogger("AUDIT_FALLBACK");

    @Override
    public void publish(AuditEventRecord event) {
        log.info(
                "auditEvent eventId={} action={} resourceType={} resourceId={} actorId={} outcome={} traceId={}",
                event.eventId(),
                event.action(),
                event.resourceType(),
                event.resourceId(),
                event.actorId(),
                event.outcome(),
                event.traceId()
        );
    }
}
