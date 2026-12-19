package com.enterprise.tfx.referencedata.api;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;

public record UpdateCurrencyPairRequest(
        @NotNull @Min(0) @Max(5)
        Integer spotLagDays,
        @NotNull @Min(0) @Max(6)
        Integer rateScale,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        @DecimalMin(value = "0.0", inclusive = false, message = "marketReferenceRate must be positive (> 0)")
        @Digits(integer = 13, fraction = 6, message = "marketReferenceRate must have at most 13 integer digits and 6 fractional digits")
        BigDecimal marketReferenceRate,
        @NotNull @Min(1) @Max(10000)
        Integer maxToleranceBps,
        @NotBlank @Pattern(regexp = "^(ACTIVE|INACTIVE)$", message = "status must be ACTIVE or INACTIVE")
        String status,
        @NotNull @Min(0)
        Long expectedVersion
) {
}
