package com.enterprise.tfx.referencedata.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateCurrencyRequest(
        @NotBlank @Pattern(regexp = "^[A-Z]{3}$", message = "code must be a 3-letter uppercase ISO 4217 code")
        String code,
        @NotBlank @Size(min = 2, max = 64)
        String name,
        @NotNull @Min(0) @Max(4)
        Integer decimalScale,
        @NotBlank @Size(min = 2, max = 16)
        String defaultCalendarCode,
        @Pattern(regexp = "^(ACTIVE|INACTIVE)$", message = "status must be ACTIVE or INACTIVE")
        String status
) {
}
