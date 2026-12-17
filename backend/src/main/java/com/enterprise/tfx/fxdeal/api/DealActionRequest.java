package com.enterprise.tfx.fxdeal.api;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DealActionRequest(
        @NotNull(message = "expectedVersion is required")
        @Min(value = 0, message = "expectedVersion must be >= 0")
        Long expectedVersion,

        @Size(max = 500, message = "reason must not exceed 500 characters")
        String reason
) {
}
