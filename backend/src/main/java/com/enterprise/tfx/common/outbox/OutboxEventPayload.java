package com.enterprise.tfx.common.outbox;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public record OutboxEventPayload(
        String aggregateType,
        UUID aggregateId,
        String eventType,
        int eventVersion,
        Map<String, Object> payload
) {
    public OutboxEventPayload {
        if (aggregateType == null || aggregateType.isBlank()) {
            throw new IllegalArgumentException("aggregateType must not be blank");
        }
        if (aggregateId == null) {
            throw new IllegalArgumentException("aggregateId must not be null");
        }
        if (eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException("eventType must not be blank");
        }
        if (eventVersion < 1) {
            throw new IllegalArgumentException("eventVersion must be >= 1");
        }
        if (payload == null) {
            payload = Map.of();
        } else {
            Map<String, Object> copy = new LinkedHashMap<>();
            for (Map.Entry<String, Object> entry : payload.entrySet()) {
                if (entry.getKey() == null) {
                    throw new IllegalArgumentException("payload keys must not be null");
                }
                copy.put(entry.getKey(), entry.getValue());
            }
            payload = Collections.unmodifiableMap(copy);
        }
    }

    public static OutboxEventPayload v1(
            String aggregateType,
            UUID aggregateId,
            String eventType,
            Map<String, Object> payload
    ) {
        return new OutboxEventPayload(aggregateType, aggregateId, eventType, 1, payload);
    }
}
