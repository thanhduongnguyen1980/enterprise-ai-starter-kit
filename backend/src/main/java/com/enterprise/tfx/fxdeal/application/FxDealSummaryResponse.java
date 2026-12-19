package com.enterprise.tfx.fxdeal.application;

import com.enterprise.tfx.fxdeal.domain.FxDealEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record FxDealSummaryResponse(
        UUID dealId,
        String dealRef,
        String productType,
        long version,
        String tradeStatus,
        String approvalMode,
        String limitCheckStatus,
        String settlementStatus,
        String accountingStatus,
        String deskCode,
        String bookCode,
        String counterpartyCode,
        String currencyPair,
        String direction,
        String baseCurrency,
        String quoteCurrency,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        BigDecimal baseAmount,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        BigDecimal dealRate,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        BigDecimal quoteAmount,
        LocalDate tradeDate,
        LocalDate valueDate,
        UUID createdBy,
        Instant createdAtUtc
) {
    public static final String MVP_SETTLEMENT_STATUS = "NOT_INITIATED";
    public static final String MVP_ACCOUNTING_STATUS = "NOT_GENERATED";

    public static FxDealSummaryResponse from(FxDealEntity entity) {
        return new FxDealSummaryResponse(
                entity.getDealId(),
                entity.getDealRef(),
                entity.getProductType(),
                entity.getVersion() == null ? 0L : entity.getVersion(),
                entity.getStatus().name(),
                entity.getApprovalMode().name(),
                entity.getLimitCheckStatus().name(),
                MVP_SETTLEMENT_STATUS,
                MVP_ACCOUNTING_STATUS,
                entity.getDeskCode(),
                entity.getBookCode(),
                entity.getCounterpartyCode(),
                entity.getCurrencyPair(),
                entity.getDirection().name(),
                entity.getBaseCurrency(),
                entity.getQuoteCurrency(),
                FxDecimalFormatter.normalizeAmount(entity.getBaseAmount(), entity.getBaseCurrency()),
                FxDecimalFormatter.normalizeRate(entity.getDealRate()),
                FxDecimalFormatter.normalizeAmount(entity.getQuoteAmount(), entity.getQuoteCurrency()),
                entity.getTradeDate(),
                entity.getValueDate(),
                entity.getCreatedBy(),
                entity.getCreatedAtUtc()
        );
    }
}
