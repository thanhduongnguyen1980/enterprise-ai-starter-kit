package com.enterprise.tfx.fxdeal.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

/**
 * Evaluates Book-level Straight-Through Processing (STP) eligibility (ADR-0003 / BR-STP-01).
 * Fail-safe default: routes to 4-eyes {@code MAKER_CHECKER} whenever STP is disabled,
 * threshold is exceeded, or a cross-currency pair lacks an active VND reference rate.
 */
public final class StpPolicyEvaluator {

    public record EvaluationResult(
            ApprovalMode approvalMode,
            BigDecimal vndEquivalentExposure,
            String rationale
    ) {
        public boolean isAutoStp() {
            return approvalMode == ApprovalMode.STP_AUTO;
        }
    }

    public EvaluationResult evaluate(
            boolean bookStpEnabled,
            BigDecimal bookStpMaxAmountVnd,
            String baseCurrency,
            String quoteCurrency,
            BigDecimal baseAmount,
            BigDecimal quoteAmount,
            Optional<BigDecimal> baseToVndReferenceRate,
            Optional<BigDecimal> quoteToVndReferenceRate
    ) {
        if (!bookStpEnabled || bookStpMaxAmountVnd == null || bookStpMaxAmountVnd.compareTo(BigDecimal.ZERO) <= 0) {
            return new EvaluationResult(
                    ApprovalMode.MAKER_CHECKER,
                    null,
                    "Book STP is disabled; 4-eyes Maker-Checker approval required."
            );
        }

        BigDecimal vndExposure = resolveVndExposure(
                baseCurrency,
                quoteCurrency,
                baseAmount,
                quoteAmount,
                baseToVndReferenceRate,
                quoteToVndReferenceRate
        );

        if (vndExposure == null) {
            return new EvaluationResult(
                    ApprovalMode.MAKER_CHECKER,
                    null,
                    "Fail-safe routing to 4-eyes Maker-Checker: no active VND reference rate available for cross pair."
            );
        }

        // Compare conservative CEILING-rounded VND exposure against the exact configured threshold (never round threshold UP).
        if (vndExposure.compareTo(bookStpMaxAmountVnd) <= 0) {
            return new EvaluationResult(
                    ApprovalMode.STP_AUTO,
                    vndExposure,
                    "Deal VND exposure (" + vndExposure.toPlainString()
                            + ") is within Book STP threshold (" + bookStpMaxAmountVnd.toPlainString() + ")."
            );
        }

        return new EvaluationResult(
                ApprovalMode.MAKER_CHECKER,
                vndExposure,
                "Deal VND exposure (" + vndExposure.toPlainString()
                        + ") exceeds Book STP threshold (" + bookStpMaxAmountVnd.toPlainString() + "); 4-eyes required."
        );
    }

    private static BigDecimal resolveVndExposure(
            String baseCurrency,
            String quoteCurrency,
            BigDecimal baseAmount,
            BigDecimal quoteAmount,
            Optional<BigDecimal> baseToVndRate,
            Optional<BigDecimal> quoteToVndRate
    ) {
        if ("VND".equals(quoteCurrency)) {
            return quoteAmount.setScale(0, RoundingMode.CEILING);
        }
        if ("VND".equals(baseCurrency)) {
            return baseAmount.setScale(0, RoundingMode.CEILING);
        }
        if (baseToVndRate != null && baseToVndRate.isPresent()
                && baseToVndRate.get().compareTo(BigDecimal.ZERO) > 0) {
            return baseAmount.multiply(baseToVndRate.get()).setScale(0, RoundingMode.CEILING);
        }
        if (quoteToVndRate != null && quoteToVndRate.isPresent()
                && quoteToVndRate.get().compareTo(BigDecimal.ZERO) > 0) {
            return quoteAmount.multiply(quoteToVndRate.get()).setScale(0, RoundingMode.CEILING);
        }
        return null;
    }
}
