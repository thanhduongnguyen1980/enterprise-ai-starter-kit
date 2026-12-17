package com.enterprise.tfx.common.outbox;

import com.enterprise.tfx.common.observability.MaskingUtils;
import com.enterprise.tfx.common.observability.TraceCorrelationFilter;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transactional Outbox event writer (ADR-0005).
 * Uses {@code Propagation.MANDATORY} so domain events are guaranteed to commit atomically
 * inside the business transaction — eliminating publish-before-commit anomalies.
 */
@Component
public class OutboxEventWriter {

    private static final Logger log = LoggerFactory.getLogger(OutboxEventWriter.class);

    private final OutboxEventRepository outboxEventRepository;
    private final Clock clock;

    public OutboxEventWriter(OutboxEventRepository outboxEventRepository, Clock clock) {
        this.outboxEventRepository = outboxEventRepository;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public UUID write(OutboxEventPayload event) {
        Instant now = clock.instant();
        UUID outboxId = UUID.randomUUID();
        String traceId = TraceCorrelationFilter.resolveCurrentTraceId(null);
        Map<String, Object> sanitizedPayload = MaskingUtils.redactMap(event.payload());

        OutboxEventEntity entity = new OutboxEventEntity(
                outboxId,
                event.aggregateType(),
                event.aggregateId(),
                event.eventType(),
                event.eventVersion(),
                sanitizedPayload,
                traceId,
                now
        );
        outboxEventRepository.save(entity);
        log.info(
                "outboxEventPersisted outboxId={} aggregateType={} aggregateId={} eventType={} traceId={}",
                outboxId,
                event.aggregateType(),
                event.aggregateId(),
                event.eventType(),
                traceId
        );
        return outboxId;
    }
}
