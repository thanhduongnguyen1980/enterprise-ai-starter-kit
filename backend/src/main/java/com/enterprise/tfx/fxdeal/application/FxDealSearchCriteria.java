package com.enterprise.tfx.fxdeal.application;

import com.enterprise.tfx.fxdeal.domain.TradeLifecycleStatus;
import java.time.LocalDate;
import java.util.UUID;

public record FxDealSearchCriteria(
        TradeLifecycleStatus status,
        String currencyPair,
        UUID counterpartyId,
        UUID bookId,
        LocalDate tradeDateFrom,
        LocalDate tradeDateTo
) {
}
