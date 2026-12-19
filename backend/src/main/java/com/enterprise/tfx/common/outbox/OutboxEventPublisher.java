package com.enterprise.tfx.common.outbox;

/**
 * Port for delivering committed transactional outbox events to a downstream transport
 * (e.g., Kafka, RabbitMQ, or structured logging adapter in MVP).
 */
@FunctionalInterface
public interface OutboxEventPublisher {

    void publish(OutboxEventMessage message);
}
