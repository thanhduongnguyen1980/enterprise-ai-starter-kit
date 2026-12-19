package com.enterprise.tfx.fxdeal.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.enterprise.tfx.common.config.JacksonConfig;
import com.enterprise.tfx.common.idempotency.RequestPayloadHasher;
import com.enterprise.tfx.fxdeal.domain.ApprovalMode;
import com.enterprise.tfx.fxdeal.domain.FxCalculator;
import com.enterprise.tfx.fxdeal.domain.FxDealException;
import com.enterprise.tfx.fxdeal.domain.FxDirection;
import com.enterprise.tfx.fxdeal.domain.StpPolicyEvaluator;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

class BigDecimalSerializationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private record SamplePayload(
            @JsonFormat(shape = JsonFormat.Shape.STRING)
            BigDecimal tinyRate
    ) {
    }

    @Test
    void jacksonWritesTinyBigDecimalAsPlainStringWithoutScientificNotation() throws Exception {
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        new JacksonConfig().tfxJacksonCustomizer().customize(builder);
        ObjectMapper mapper = builder.build();

        String json = mapper.writeValueAsString(new SamplePayload(new BigDecimal("0.0000001")));
        assertThat(json).isEqualTo("{\"tinyRate\":\"0.0000001\"}");
    }

    @Test
    void requestPayloadHasherProducesIdenticalHashForEquivalentBigDecimals() {
        RequestPayloadHasher hasher = new RequestPayloadHasher();
        String h1 = hasher.sha256Hex(Map.of("amount", new BigDecimal("1000")));
        String h2 = hasher.sha256Hex(Map.of("amount", new BigDecimal("1000.00")));
        String h3 = hasher.sha256Hex(Map.of("amount", new BigDecimal("1E+3")));
        assertThat(h1).isEqualTo(h2).isEqualTo(h3);
    }

    @Test
    void createFxDealRequestRejectsZeroNegativeAndOverflowDigits() {
        CreateFxDealRequest invalid = new CreateFxDealRequest(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "USD/VND",
                FxDirection.BUY,
                new BigDecimal("0.00"),
                new BigDecimal("10000000000000.000000"), // 14 integer digits (> 13 for NUMERIC(19,6))
                LocalDate.of(2026, 12, 21),
                null
        );
        Set<ConstraintViolation<CreateFxDealRequest>> violations = validator.validate(invalid);
        assertThat(violations).extracting(v -> v.getPropertyPath().toString())
                .containsExactlyInAnyOrder("baseAmount", "dealRate");
    }

    @Test
    void fxCalculatorEnforcesNumeric19_6RateBound() {
        FxCalculator calculator = new FxCalculator();
        assertThatThrownBy(() -> calculator.normalizeAndValidateDealRate(
                new BigDecimal("10000000000000.000000"), 6, null, 200
        )).isInstanceOf(FxDealException.class);
    }

    @Test
    void stpPolicyEvaluatorDoesNotRoundThresholdUpToBypass4Eyes() {
        StpPolicyEvaluator evaluator = new StpPolicyEvaluator();
        StpPolicyEvaluator.EvaluationResult result = evaluator.evaluate(
                true,
                new BigDecimal("1000000.25"),
                "USD",
                "VND",
                new BigDecimal("1"),
                new BigDecimal("1000001"),
                Optional.empty(),
                Optional.empty()
        );
        assertThat(result.approvalMode()).isEqualTo(ApprovalMode.MAKER_CHECKER);
    }
}
