package com.enterprise.tfx.common.outbox;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Immutable snapshot of an {@link OutboxEventEntity} passed to {@link OutboxEventPublisher}
 * adapters so downstream publishers never couple to or mutate JPA entities.
 */
public record OutboxEventMessage(
        UUID outboxId,
        String aggregateType,
        UUID aggregateId,
        String eventType,
        int eventVersion,
        Map<String, Object> payload,
        String traceId,
        Instant occurredAtUtc,
        int retryCount
) {
    public OutboxEventMessage {
        if (payload == null || payload.isEmpty()) {
            payload = Map.of();
        } else {
            payload = Collections.unmodifiableMap(new LinkedHashMap<>(payload));
        }
    }

    public static OutboxEventMessage from(OutboxEventEntity entity) {
        return new OutboxEventMessage(
                entity.getOutboxId(),
                entity.getAggregateType(),
                entity.getAggregateId(),
                entity.getEventType(),
                entity.getEventVersion(),
                entity.getPayload(),
                entity.getTraceId(),
                entity.getOccurredAtUtc(),
                entity.getRetryCount()
        );
    }
}
