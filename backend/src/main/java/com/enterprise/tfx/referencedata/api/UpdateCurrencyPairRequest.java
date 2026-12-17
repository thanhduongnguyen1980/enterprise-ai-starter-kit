package com.enterprise.tfx.referencedata.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record UpdateCurrencyPairRequest(
        @NotNull @Min(0) @Max(5)
        Integer spotLagDays,
        @NotNull @Min(0) @Max(6)
        Integer rateScale,
        @Pattern(regexp = "^[0-9]+(\\.[0-9]{1,6})?$", message = "marketReferenceRate must be a positive decimal with up to 6 decimals")
        String marketReferenceRate,
        @NotNull @Min(1) @Max(10000)
        Integer maxToleranceBps,
        @NotBlank @Pattern(regexp = "^(ACTIVE|INACTIVE)$", message = "status must be ACTIVE or INACTIVE")
        String status,
        @NotNull @Min(0)
        Long expectedVersion
) {
}
