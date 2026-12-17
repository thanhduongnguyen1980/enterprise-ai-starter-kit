package com.enterprise.tfx.referencedata.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record CreateHolidayRequest(
        @NotBlank @Pattern(regexp = "^[A-Z]{3}$", message = "currencyCode must be a 3-letter uppercase ISO 4217 code")
        String currencyCode,
        @NotBlank @Size(min = 2, max = 16)
        String calendarCode,
        @NotNull
        LocalDate holidayDate,
        @NotBlank @Size(min = 2, max = 128)
        String holidayName,
        @Pattern(regexp = "^(ACTIVE|INACTIVE)$", message = "status must be ACTIVE or INACTIVE")
        String status
) {
}
