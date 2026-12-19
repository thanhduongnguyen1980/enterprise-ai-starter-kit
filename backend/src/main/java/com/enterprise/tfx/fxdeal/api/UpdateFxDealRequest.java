package com.enterprise.tfx.fxdeal.api;

import com.enterprise.tfx.fxdeal.domain.FxDirection;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record UpdateFxDealRequest(
        @NotNull(message = "bookId is required")
        UUID bookId,

        @NotNull(message = "counterpartyId is required")
        UUID counterpartyId,

        @NotBlank(message = "currencyPair is required")
        @Pattern(regexp = "^[A-Z]{3}/[A-Z]{3}$", message = "currencyPair must match BASE/QUOTE (e.g. USD/VND)")
        String currencyPair,

        @NotNull(message = "direction is required")
        FxDirection direction,

        @JsonFormat(shape = JsonFormat.Shape.STRING)
        @NotNull(message = "baseAmount is required")
        @DecimalMin(value = "0.0", inclusive = false, message = "baseAmount must be positive (> 0)")
        @Digits(integer = 15, fraction = 4, message = "baseAmount must have at most 15 integer digits and 4 fractional digits")
        BigDecimal baseAmount,

        @JsonFormat(shape = JsonFormat.Shape.STRING)
        @NotNull(message = "dealRate is required")
        @DecimalMin(value = "0.0", inclusive = false, message = "dealRate must be positive (> 0)")
        @Digits(integer = 13, fraction = 6, message = "dealRate must have at most 13 integer digits and 6 fractional digits")
        BigDecimal dealRate,

        @NotNull(message = "valueDate is required")
        LocalDate valueDate,

        @Size(max = 500, message = "remarks must not exceed 500 characters")
        String remarks,

        @NotNull(message = "expectedVersion is required")
        @Min(value = 0, message = "expectedVersion must be >= 0")
        Long expectedVersion
) {
}
