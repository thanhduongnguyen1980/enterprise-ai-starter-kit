package com.enterprise.tfx.limit.application;

import com.enterprise.tfx.limit.domain.CounterpartyLimitEntity;
import com.enterprise.tfx.limit.domain.CounterpartyLimitEntity.LimitStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

public record CounterpartyLimitResponse(
        UUID limitId,
        UUID counterpartyId,
        String counterpartyCode,
        String counterpartyLegalName,
        int tier,
        String limitCurrency,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        BigDecimal limitAmountVnd,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        BigDecimal warningThresholdPct,
        LimitStatus status,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        BigDecimal reservedAmountVnd,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        BigDecimal consumedAmountVnd,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        BigDecimal availableAmountVnd,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        BigDecimal utilizationPct,
        long version,
        Instant createdAtUtc,
        Instant updatedAtUtc
) {
    private static final BigDecimal ZERO_AMOUNT = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    public static CounterpartyLimitResponse from(
            CounterpartyLimitEntity entity,
            String counterpartyCode,
            String counterpartyLegalName,
            BigDecimal reservedAmountVnd,
            BigDecimal consumedAmountVnd
    ) {
        BigDecimal limitAmt = entity.getLimitAmountVnd().setScale(4, RoundingMode.HALF_UP);
        BigDecimal reserved = reservedAmountVnd == null ? ZERO_AMOUNT : reservedAmountVnd.setScale(4, RoundingMode.HALF_UP);
        BigDecimal consumed = consumedAmountVnd == null ? ZERO_AMOUNT : consumedAmountVnd.setScale(4, RoundingMode.HALF_UP);
        BigDecimal totalUsed = reserved.add(consumed);
        BigDecimal available = limitAmt.subtract(totalUsed);
        if (available.signum() < 0) {
            available = ZERO_AMOUNT;
        }
        BigDecimal utilPct = limitAmt.signum() > 0
                ? totalUsed.multiply(ONE_HUNDRED).divide(limitAmt, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        return new CounterpartyLimitResponse(
                entity.getLimitId(),
                entity.getCounterpartyId(),
                counterpartyCode,
                counterpartyLegalName,
                entity.getTier(),
                entity.getLimitCurrency(),
                limitAmt,
                entity.getWarningThresholdPct().setScale(2, RoundingMode.HALF_UP),
                entity.getStatus(),
                reserved,
                consumed,
                available,
                utilPct,
                entity.getVersion() == null ? 0L : entity.getVersion(),
                entity.getCreatedAtUtc(),
                entity.getUpdatedAtUtc()
        );
    }
}
