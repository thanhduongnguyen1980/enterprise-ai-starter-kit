package com.enterprise.tfx.referencedata.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateCurrencyRequest(
        @NotBlank @Size(min = 2, max = 64)
        String name,
        @NotNull @Min(0) @Max(4)
        Integer decimalScale,
        @NotBlank @Size(min = 2, max = 16)
        String defaultCalendarCode,
        @NotBlank @Pattern(regexp = "^(ACTIVE|INACTIVE)$", message = "status must be ACTIVE or INACTIVE")
        String status,
        @NotNull @Min(0)
        Long expectedVersion
) {
}
