package com.enterprise.tfx.limit.application;

import com.enterprise.tfx.limit.domain.LimitUtilizationEntity;
import com.enterprise.tfx.limit.domain.LimitUtilizationEntity.UtilizationStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

public record LimitUtilizationResponse(
        UUID utilizationId,
        UUID counterpartyId,
        String counterpartyCode,
        String counterpartyLegalName,
        UUID dealId,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        BigDecimal reservedAmountVnd,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        BigDecimal consumedAmountVnd,
        UtilizationStatus status,
        long version,
        Instant createdAtUtc,
        Instant updatedAtUtc
) {
    public static LimitUtilizationResponse from(
            LimitUtilizationEntity entity,
            String counterpartyCode,
            String counterpartyLegalName
    ) {
        return new LimitUtilizationResponse(
                entity.getUtilizationId(),
                entity.getCounterpartyId(),
                counterpartyCode,
                counterpartyLegalName,
                entity.getDealId(),
                entity.getReservedAmountVnd().setScale(4, RoundingMode.HALF_UP),
                entity.getConsumedAmountVnd().setScale(4, RoundingMode.HALF_UP),
                entity.getStatus(),
                entity.getVersion() == null ? 0L : entity.getVersion(),
                entity.getCreatedAtUtc(),
                entity.getUpdatedAtUtc()
        );
    }
}
