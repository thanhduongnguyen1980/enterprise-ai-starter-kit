package com.enterprise.tfx.referencedata.application;

import com.enterprise.tfx.referencedata.domain.CurrencyPairEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

public record CurrencyPairResponse(
        UUID pairId,
        String symbol,
        String baseCurrency,
        String quoteCurrency,
        int spotLagDays,
        int rateScale,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        BigDecimal marketReferenceRate,
        int maxToleranceBps,
        String status,
        long version
) {
    public static CurrencyPairResponse from(CurrencyPairEntity entity) {
        BigDecimal refRate = entity.getMarketReferenceRate();
        BigDecimal normalizedRate = refRate == null
                ? null
                : refRate.setScale(entity.getRateScale(), RoundingMode.HALF_UP);
        return new CurrencyPairResponse(
                entity.getPairId(),
                entity.getSymbol(),
                entity.getBaseCurrency(),
                entity.getQuoteCurrency(),
                entity.getSpotLagDays(),
                entity.getRateScale(),
                normalizedRate,
                entity.getMaxToleranceBps(),
                entity.getStatus().name(),
                entity.getVersion() == null ? 0L : entity.getVersion()
        );
    }
}
