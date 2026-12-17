package com.enterprise.tfx.fxdeal.api;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DealReasonActionRequest(
        @NotNull(message = "expectedVersion is required")
        @Min(value = 0, message = "expectedVersion must be >= 0")
        Long expectedVersion,

        @NotBlank(message = "reason is required")
        @Size(min = 3, max = 500, message = "reason must be between 3 and 500 characters")
        String reason
) {
}
