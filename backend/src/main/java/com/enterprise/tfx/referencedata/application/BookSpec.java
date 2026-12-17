package com.enterprise.tfx.referencedata.application;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Public cross-module immutable specification of an active trading book and its STP policy.
 */
public record BookSpec(
        UUID bookId,
        UUID deskId,
        String deskCode,
        String code,
        String name,
        String baseCurrency,
        boolean stpEnabled,
        BigDecimal stpMaxAmountVnd
) {
}
