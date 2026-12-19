package com.enterprise.tfx.referencedata.api;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record UpdateBookStpConfigRequest(
        @NotNull(message = "stpEnabled is required")
        Boolean stpEnabled,

        @JsonFormat(shape = JsonFormat.Shape.STRING)
        @DecimalMin(value = "0.0", inclusive = false, message = "stpMaxAmountVnd must be positive (> 0) when provided")
        @Digits(integer = 15, fraction = 4, message = "stpMaxAmountVnd must have at most 15 integer digits and 4 fractional digits")
        BigDecimal stpMaxAmountVnd,

        @NotNull(message = "expectedVersion is required")
        @Min(value = 0, message = "expectedVersion must be >= 0")
        Long expectedVersion
) {
}
