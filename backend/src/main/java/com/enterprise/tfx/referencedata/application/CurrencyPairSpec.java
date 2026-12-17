package com.enterprise.tfx.referencedata.application;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Public cross-module immutable specification of an active currency pair and its precision rules.
 */
public record CurrencyPairSpec(
        UUID pairId,
        String symbol,
        String baseCurrency,
        String quoteCurrency,
        int baseDecimalScale,
        int quoteDecimalScale,
        int spotLagDays,
        int rateScale,
        BigDecimal marketReferenceRate,
        int maxToleranceBps
) {
}
