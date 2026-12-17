package com.enterprise.tfx.referencedata.application;

import com.enterprise.tfx.referencedata.domain.CurrencyPairEntity;
import java.math.BigDecimal;
import java.util.UUID;

public record CurrencyPairResponse(
        UUID pairId,
        String symbol,
        String baseCurrency,
        String quoteCurrency,
        int spotLagDays,
        int rateScale,
        String marketReferenceRate,
        int maxToleranceBps,
        String status,
        long version
) {
    public static CurrencyPairResponse from(CurrencyPairEntity entity) {
        BigDecimal refRate = entity.getMarketReferenceRate();
        return new CurrencyPairResponse(
                entity.getPairId(),
                entity.getSymbol(),
                entity.getBaseCurrency(),
                entity.getQuoteCurrency(),
                entity.getSpotLagDays(),
                entity.getRateScale(),
                refRate == null ? null : refRate.toPlainString(),
                entity.getMaxToleranceBps(),
                entity.getStatus().name(),
                entity.getVersion() == null ? 0L : entity.getVersion()
        );
    }
}
