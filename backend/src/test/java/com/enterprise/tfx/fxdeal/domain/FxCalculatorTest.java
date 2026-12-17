package com.enterprise.tfx.fxdeal.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.enterprise.tfx.common.api.DomainErrorCategory;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class FxCalculatorTest {

    private final FxCalculator calculator = new FxCalculator();

    @Test
    void calculatesQuoteAmountWithHalfUpRoundingAndScaleValidation() {
        BigDecimal base = calculator.normalizeAndValidateBaseAmount(new BigDecimal("1000000.00"), 2);
        BigDecimal rate = calculator.normalizeAndValidateDealRate(
                new BigDecimal("25000.000000"), 6, new BigDecimal("25400.000000"), 200
        );
        BigDecimal quote = calculator.calculateQuoteAmount(base, rate, 0);

        assertThat(base.toPlainString()).isEqualTo("1000000.00");
        assertThat(rate.toPlainString()).isEqualTo("25000.000000");
        assertThat(quote.toPlainString()).isEqualTo("25000000000");

        // Half-up rounding test on VND (scale 0): 100.00 * 25000.005 = 2500000.5 -> 2500001
        BigDecimal rounded = calculator.calculateQuoteAmount(new BigDecimal("100.00"), new BigDecimal("25000.005000"), 0);
        assertThat(rounded.toPlainString()).isEqualTo("2500001");
    }

    @Test
    void rejectsExcessiveCurrencyScaleAndOutOfToleranceRates() {
        // VND has scale 0 -> 1000.5 rejected
        assertThatThrownBy(() -> calculator.normalizeAndValidateBaseAmount(new BigDecimal("1000.5"), 0))
                .isInstanceOf(FxDealException.class)
                .satisfies(ex -> {
                    FxDealException fde = (FxDealException) ex;
                    assertThat(fde.getCategory()).isEqualTo(DomainErrorCategory.UNPROCESSABLE_ENTITY);
                    assertThat(fde.getErrorCode()).isEqualTo(FxDealErrorCode.BUSINESS_RULE_VIOLATION);
                });

        // USD has scale 2 -> 100.123 rejected
        assertThatThrownBy(() -> calculator.normalizeAndValidateBaseAmount(new BigDecimal("100.123"), 2))
                .isInstanceOf(FxDealException.class);

        // Ref = 25000, ±200 bps => [24500, 25500]. Exact boundary 25500 passes; 25500.01 fails.
        assertThat(calculator.normalizeAndValidateDealRate(
                new BigDecimal("25500.000000"), 6, new BigDecimal("25000.000000"), 200
        )).isEqualByComparingTo("25500.000000");

        assertThatThrownBy(() -> calculator.normalizeAndValidateDealRate(
                new BigDecimal("25500.010000"), 6, new BigDecimal("25000.000000"), 200
        ))
                .isInstanceOf(FxDealException.class)
                .satisfies(ex -> assertThat(((FxDealException) ex).getErrorCode())
                        .isEqualTo(FxDealErrorCode.BUSINESS_RULE_VIOLATION));
    }
}
