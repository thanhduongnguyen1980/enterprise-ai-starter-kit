package com.enterprise.tfx.referencedata.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateCounterpartyRequest(
        @NotBlank @Pattern(regexp = "^[A-Z0-9_]{2,32}$", message = "code must be 2..32 uppercase letters, digits, or underscores")
        String code,
        @NotBlank @Size(min = 2, max = 160)
        String legalName,
        @Size(max = 11)
        String bicCode,
        @NotBlank @Pattern(regexp = "^(BANK|INTERBANK|CORPORATE|FI|CENTRAL_BANK)$", message = "partyType must be BANK, INTERBANK, CORPORATE, FI, or CENTRAL_BANK")
        String partyType,
        @Size(max = 16)
        String riskRating,
        @Pattern(regexp = "^(ACTIVE|INACTIVE)$", message = "status must be ACTIVE or INACTIVE")
        String status
) {
}
