package com.enterprise.tfx.referencedata.api;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record UpdateBookStpConfigRequest(
        @NotNull(message = "stpEnabled is required")
        Boolean stpEnabled,

        @Pattern(
                regexp = "^[0-9]+(\\.[0-9]{1,4})?$",
                message = "stpMaxAmountVnd must be a non-negative decimal string with at most 4 decimal places"
        )
        String stpMaxAmountVnd,

        @NotNull(message = "expectedVersion is required")
        @Min(value = 0, message = "expectedVersion must be >= 0")
        Long expectedVersion
) {
}
