package com.enterprise.tfx.fxdeal.application;

import com.enterprise.tfx.fxdeal.domain.FxDealLegEntity;
import java.math.BigDecimal;
import java.time.LocalDate;

public record FxDealLegResponse(
        int legNumber,
        String legRole,
        String payReceive,
        String currency,
        String amount,
        LocalDate valueDate
) {
    public static FxDealLegResponse from(FxDealLegEntity entity) {
        return new FxDealLegResponse(
                entity.getLegNumber(),
                entity.getLegRole(),
                entity.getPayReceive().name(),
                entity.getCurrency(),
                FxDecimalFormatter.formatAmount(entity.getAmount(), entity.getCurrency()),
                entity.getValueDate()
        );
    }
}
