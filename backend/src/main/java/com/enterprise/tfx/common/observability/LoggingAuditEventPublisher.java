package com.enterprise.tfx.common.observability;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Fallback structured log audit publisher used when DatabaseAuditEventPublisher (@Primary) is not active (e.g., slices).
 */
@Component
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
