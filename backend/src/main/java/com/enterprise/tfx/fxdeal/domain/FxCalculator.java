package com.enterprise.tfx.fxdeal.domain;

import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.FieldValidationError;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Pure BigDecimal FX Spot calculation & precision/tolerance validator (BR-FX-01..04).
 * Never uses IEEE-754 floating-point arithmetic.
 */
public final class FxCalculator {

    private static final BigDecimal BASIS_POINTS_DIVISOR = BigDecimal.valueOf(10_000L);

    public BigDecimal normalizeAndValidateBaseAmount(BigDecimal rawAmount, int baseDecimalScale) {
        if (rawAmount == null || rawAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new FxDealException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    FxDealErrorCode.BUSINESS_RULE_VIOLATION,
                    "Base amount must be strictly greater than zero.",
                    List.of(new FieldValidationError("baseAmount", "must be greater than 0"))
            );
        }
        int effectiveScale = Math.max(0, rawAmount.stripTrailingZeros().scale());
        if (effectiveScale > baseDecimalScale) {
            throw new FxDealException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    FxDealErrorCode.BUSINESS_RULE_VIOLATION,
                    "Base amount precision exceeds maximum currency decimal scale (" + baseDecimalScale + ").",
                    List.of(new FieldValidationError(
                            "baseAmount",
                            "maximum " + baseDecimalScale + " decimal places allowed for base currency"
                    ))
            );
        }
        return rawAmount.setScale(baseDecimalScale, RoundingMode.HALF_UP);
    }

    public BigDecimal normalizeAndValidateDealRate(
            BigDecimal rawRate,
            int rateScale,
            BigDecimal marketReferenceRate,
            int maxToleranceBps
    ) {
        if (rawRate == null || rawRate.compareTo(BigDecimal.ZERO) <= 0) {
            throw new FxDealException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    FxDealErrorCode.BUSINESS_RULE_VIOLATION,
                    "Deal rate must be strictly greater than zero.",
                    List.of(new FieldValidationError("dealRate", "must be greater than 0"))
            );
        }
        int effectiveScale = Math.max(0, rawRate.stripTrailingZeros().scale());
        if (effectiveScale > rateScale) {
            throw new FxDealException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    FxDealErrorCode.BUSINESS_RULE_VIOLATION,
                    "Deal rate precision exceeds pair rate scale (" + rateScale + ").",
                    List.of(new FieldValidationError(
                            "dealRate",
                            "maximum " + rateScale + " decimal places allowed for this currency pair"
                    ))
            );
        }
        BigDecimal normalized = rawRate.setScale(rateScale, RoundingMode.HALF_UP);

        if (marketReferenceRate != null && marketReferenceRate.compareTo(BigDecimal.ZERO) > 0) {
            // Exact cross-multiplied tolerance check: |dealRate - ref| * 10_000 <= ref * maxToleranceBps
            BigDecimal absDiff = normalized.subtract(marketReferenceRate).abs();
            BigDecimal lhs = absDiff.multiply(BASIS_POINTS_DIVISOR);
            BigDecimal rhs = marketReferenceRate.multiply(BigDecimal.valueOf(maxToleranceBps));
            if (lhs.compareTo(rhs) > 0) {
                throw new FxDealException(
                        DomainErrorCategory.UNPROCESSABLE_ENTITY,
                        FxDealErrorCode.BUSINESS_RULE_VIOLATION,
                        "Deal rate deviates beyond allowed tolerance of ±" + maxToleranceBps
                                + " bps from market reference rate (" + marketReferenceRate.toPlainString() + ").",
                        List.of(new FieldValidationError(
                                "dealRate",
                                "outside ±" + maxToleranceBps + " bps tolerance band"
                        ))
                );
            }
        }
        return normalized;
    }

    public BigDecimal calculateQuoteAmount(BigDecimal baseAmount, BigDecimal dealRate, int quoteDecimalScale) {
        if (baseAmount == null || dealRate == null) {
            throw new IllegalArgumentException("baseAmount and dealRate must not be null");
        }
        BigDecimal quoteAmount = baseAmount.multiply(dealRate).setScale(quoteDecimalScale, RoundingMode.HALF_UP);
        if (quoteAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new FxDealException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    FxDealErrorCode.BUSINESS_RULE_VIOLATION,
                    "Calculated quote amount rounds to zero; increase baseAmount or dealRate."
            );
        }
        return quoteAmount;
    }
}
