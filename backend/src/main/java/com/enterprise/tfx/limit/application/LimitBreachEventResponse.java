package com.enterprise.tfx.limit.application;

import com.enterprise.tfx.limit.domain.LimitBreachEventEntity;
import com.enterprise.tfx.limit.domain.LimitBreachEventEntity.BreachType;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

public record LimitBreachEventResponse(
        UUID breachId,
        UUID counterpartyId,
        String counterpartyCode,
        String counterpartyLegalName,
        UUID dealId,
        BreachType breachType,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        BigDecimal requestedAmountVnd,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        BigDecimal availableLimitVnd,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        BigDecimal currentUtilizationVnd,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        BigDecimal limitAmountVnd,
        UUID overrideUserId,
        String overrideReason,
        Instant occurredAtUtc
) {
    public static LimitBreachEventResponse from(
            LimitBreachEventEntity entity,
            String counterpartyCode,
            String counterpartyLegalName
    ) {
        return new LimitBreachEventResponse(
                entity.getBreachId(),
                entity.getCounterpartyId(),
                counterpartyCode,
                counterpartyLegalName,
                entity.getDealId(),
                entity.getBreachType(),
                entity.getRequestedAmountVnd().setScale(4, RoundingMode.HALF_UP),
                entity.getAvailableLimitVnd().setScale(4, RoundingMode.HALF_UP),
                entity.getCurrentUtilizationVnd().setScale(4, RoundingMode.HALF_UP),
                entity.getLimitAmountVnd().setScale(4, RoundingMode.HALF_UP),
                entity.getOverrideUserId(),
                entity.getOverrideReason(),
                entity.getOccurredAtUtc()
        );
    }
}
