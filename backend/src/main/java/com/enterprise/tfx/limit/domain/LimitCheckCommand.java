package com.enterprise.tfx.limit.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record LimitCheckCommand(
        UUID dealId,
        UUID counterpartyId,
        String productType,
        String exposureCurrency,
        BigDecimal exposureAmount,
        LocalDate tradeDate
) {
}
