package com.enterprise.tfx.fxdeal.application;

import com.enterprise.tfx.fxdeal.domain.TradeEventEntity;
import java.time.Instant;
import java.util.UUID;

public record TradeEventResponse(
        UUID eventId,
        int tradeVersion,
        String eventType,
        String fromStatus,
        String toStatus,
        UUID actorId,
        String reason,
        String traceId,
        Instant occurredAtUtc
) {
    public static TradeEventResponse from(TradeEventEntity entity) {
        return new TradeEventResponse(
                entity.getEventId(),
                entity.getTradeVersion(),
                entity.getEventType(),
                entity.getFromStatus(),
                entity.getToStatus(),
                entity.getActorId(),
                entity.getReason(),
                entity.getTraceId(),
                entity.getOccurredAtUtc()
        );
    }
}
