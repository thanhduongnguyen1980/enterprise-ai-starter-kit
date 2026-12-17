package com.enterprise.tfx.fxdeal.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class StpPolicyEvaluatorTest {

    private final StpPolicyEvaluator evaluator = new StpPolicyEvaluator();

    @Test
    void routesToMakerCheckerWhenStpDisabledOrThresholdExceededAndAutoBooksWhenWithinThreshold() {
        // STP disabled -> MAKER_CHECKER
        var disabled = evaluator.evaluate(
                false, new BigDecimal("5000000000"),
                "USD", "VND", new BigDecimal("100000.00"), new BigDecimal("2500000000"),
                Optional.empty(), Optional.empty()
        );
        assertThat(disabled.approvalMode()).isEqualTo(ApprovalMode.MAKER_CHECKER);

        // STP enabled and exact threshold 5B VND -> STP_AUTO
        var atLimit = evaluator.evaluate(
                true, new BigDecimal("5000000000"),
                "USD", "VND", new BigDecimal("200000.00"), new BigDecimal("5000000000"),
                Optional.empty(), Optional.empty()
        );
        assertThat(atLimit.approvalMode()).isEqualTo(ApprovalMode.STP_AUTO);
        assertThat(atLimit.vndEquivalentExposure()).isEqualByComparingTo("5000000000");

        // STP enabled and exceeds 5B VND -> MAKER_CHECKER
        var aboveLimit = evaluator.evaluate(
                true, new BigDecimal("5000000000"),
                "USD", "VND", new BigDecimal("200001.00"), new BigDecimal("5000025000"),
                Optional.empty(), Optional.empty()
        );
        assertThat(aboveLimit.approvalMode()).isEqualTo(ApprovalMode.MAKER_CHECKER);
    }

    @Test
    void convertsCrossPairsToVndAndFailsSafeToMakerCheckerWhenVndRateMissing() {
        // EUR/USD: 100,000 EUR * 27,500 EUR/VND = 2,750,000,000 VND <= 5B -> STP_AUTO
        var crossWithin = evaluator.evaluate(
                true, new BigDecimal("5000000000"),
                "EUR", "USD", new BigDecimal("100000.00"), new BigDecimal("108500.00"),
                Optional.of(new BigDecimal("27500.000000")), Optional.of(new BigDecimal("25400.000000"))
        );
        assertThat(crossWithin.approvalMode()).isEqualTo(ApprovalMode.STP_AUTO);
        assertThat(crossWithin.vndEquivalentExposure()).isEqualByComparingTo("2750000000");

        // Cross pair with NO active VND reference rate -> fail-safe MAKER_CHECKER
        var failSafe = evaluator.evaluate(
                true, new BigDecimal("5000000000"),
                "CHF", "CAD", new BigDecimal("1000.00"), new BigDecimal("1500.00"),
                Optional.empty(), Optional.empty()
        );
        assertThat(failSafe.approvalMode()).isEqualTo(ApprovalMode.MAKER_CHECKER);
        assertThat(failSafe.vndEquivalentExposure()).isNull();
    }
}
