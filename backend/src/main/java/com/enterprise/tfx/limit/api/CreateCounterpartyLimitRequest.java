package com.enterprise.tfx.limit.api;

import com.enterprise.tfx.limit.domain.CounterpartyLimitEntity.LimitStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

public record CreateCounterpartyLimitRequest(
        @NotNull(message = "counterpartyId is required")
        UUID counterpartyId,

        @NotNull(message = "tier is required")
        @Min(value = 1, message = "tier must be between 1 and 5")
        @Max(value = 5, message = "tier must be between 1 and 5")
        Integer tier,

        @NotBlank(message = "limitCurrency is required")
        @Pattern(regexp = "^VND$", message = "limitCurrency must be VND")
        String limitCurrency,

        @JsonFormat(shape = JsonFormat.Shape.STRING)
        @NotNull(message = "limitAmountVnd is required")
        @DecimalMin(value = "0.0", inclusive = false, message = "limitAmountVnd must be positive (> 0)")
        @Digits(integer = 15, fraction = 4, message = "limitAmountVnd must have at most 15 integer digits and 4 fractional digits")
        BigDecimal limitAmountVnd,

        @JsonFormat(shape = JsonFormat.Shape.STRING)
        @NotNull(message = "warningThresholdPct is required")
        @DecimalMin(value = "50.00", inclusive = true, message = "warningThresholdPct must be at least 50.00")
        @DecimalMax(value = "99.00", inclusive = true, message = "warningThresholdPct must be at most 99.00")
        @Digits(integer = 2, fraction = 2, message = "warningThresholdPct must have at most 2 integer digits and 2 fractional digits")
        BigDecimal warningThresholdPct,

        LimitStatus status,

        @NotBlank(message = "reason is required")
        @Size(min = 3, max = 500, message = "reason must be between 3 and 500 characters")
        String reason
) {
}
