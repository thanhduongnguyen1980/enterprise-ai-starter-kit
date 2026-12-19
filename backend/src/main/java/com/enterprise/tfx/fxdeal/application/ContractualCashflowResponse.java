package com.enterprise.tfx.fxdeal.application;

import com.enterprise.tfx.fxdeal.domain.ContractualCashflowEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record ContractualCashflowResponse(
        UUID cashflowId,
        String direction,
        String currency,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        BigDecimal amount,
        LocalDate valueDate,
        String status
) {
    public static ContractualCashflowResponse from(ContractualCashflowEntity entity) {
        return new ContractualCashflowResponse(
                entity.getCashflowId(),
                entity.getDirection().name(),
                entity.getCurrency(),
                FxDecimalFormatter.normalizeAmount(entity.getAmount(), entity.getCurrency()),
                entity.getValueDate(),
                entity.getStatus().name()
        );
    }
}
