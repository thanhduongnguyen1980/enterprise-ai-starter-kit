package com.enterprise.tfx.fxdeal.application;

import com.enterprise.tfx.fxdeal.domain.FxDirection;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record UpdateFxDealCommand(
        UUID bookId,
        UUID counterpartyId,
        String currencyPair,
        FxDirection direction,
        BigDecimal baseAmount,
        BigDecimal dealRate,
        LocalDate valueDate,
        String remarks,
        long expectedVersion
) {
}
