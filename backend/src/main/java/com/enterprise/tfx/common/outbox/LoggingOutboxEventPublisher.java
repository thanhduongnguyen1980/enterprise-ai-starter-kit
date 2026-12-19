package com.enterprise.tfx.common.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

/**
 * Default {@link OutboxEventPublisher} used until an external message broker adapter is wired.
 * Emits metadata only (never raw payload contents) to structured ECS logs.
 */
@Component
@ConditionalOnMissingBean(OutboxEventPublisher.class)
public class LoggingOutboxEventPublisher implements OutboxEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(LoggingOutboxEventPublisher.class);

    @Override
    public void publish(OutboxEventMessage message) {
        log.info(
                "outboxEventRelayed outboxId={} aggregateType={} aggregateId={} eventType={} eventVersion={} retryCount={} traceId={}",
                message.outboxId(),
                message.aggregateType(),
                message.aggregateId(),
                message.eventType(),
                message.eventVersion(),
                message.retryCount(),
                message.traceId()
        );
    }
}
