package com.enterprise.tfx.referencedata.api;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record UpdateHolidayRequest(
        @NotBlank @Size(min = 2, max = 16)
        String calendarCode,
        @NotNull
        LocalDate holidayDate,
        @NotBlank @Size(min = 2, max = 128)
        String holidayName,
        @NotBlank @Pattern(regexp = "^(ACTIVE|INACTIVE)$", message = "status must be ACTIVE or INACTIVE")
        String status,
        @NotNull @Min(0)
        Long expectedVersion
) {
}
