package com.enterprise.tfx.fxdeal.application;

import com.enterprise.tfx.fxdeal.domain.ContractualCashflowEntity;
import java.time.LocalDate;
import java.util.UUID;

public record ContractualCashflowResponse(
        UUID cashflowId,
        String direction,
        String currency,
        String amount,
        LocalDate valueDate,
        String status
) {
    public static ContractualCashflowResponse from(ContractualCashflowEntity entity) {
        return new ContractualCashflowResponse(
                entity.getCashflowId(),
                entity.getDirection().name(),
                entity.getCurrency(),
                FxDecimalFormatter.formatAmount(entity.getAmount(), entity.getCurrency()),
                entity.getValueDate(),
                entity.getStatus().name()
        );
    }
}
