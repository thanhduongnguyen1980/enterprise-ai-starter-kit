package com.enterprise.tfx.common.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Fallback;
import org.springframework.stereotype.Component;

/**
 * Default fallback {@link OutboxEventPublisher} used until an external message broker
 * adapter bean is registered. Emits metadata only (never raw payload contents) to
 * structured ECS logs.
 *
 * <p>Uses Spring 6.2 {@link Fallback} so any custom {@link OutboxEventPublisher} bean
 * overrides this default cleanly regardless of bean registration order.
 */
@Component
@Fallback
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
