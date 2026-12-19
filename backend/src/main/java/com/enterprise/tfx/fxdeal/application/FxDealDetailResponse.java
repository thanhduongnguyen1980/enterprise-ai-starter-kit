package com.enterprise.tfx.fxdeal.application;

import com.enterprise.tfx.fxdeal.domain.ContractualCashflowEntity;
import com.enterprise.tfx.fxdeal.domain.FxDealEntity;
import com.enterprise.tfx.fxdeal.domain.FxDealLegEntity;
import com.enterprise.tfx.fxdeal.domain.TradeEventEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record FxDealDetailResponse(
        UUID dealId,
        String dealRef,
        String productType,
        long version,
        int tradeVersion,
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
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        BigDecimal marketReferenceRate,
        LocalDate tradeDate,
        LocalDate valueDate,
        String remarks,
        UUID createdBy,
        Instant createdAtUtc,
        Instant submittedAtUtc,
        UUID approvedBy,
        Instant approvedAtUtc,
        UUID rejectedBy,
        String rejectionReason,
        UUID cancelledBy,
        String cancellationReason,
        UUID updatedBy,
        Instant updatedAtUtc,
        List<FxDealLegResponse> legs,
        List<ContractualCashflowResponse> contractualCashflows,
        List<TradeEventResponse> tradeEvents
) {
    public FxDealDetailResponse {
        legs = legs == null ? List.of() : List.copyOf(legs);
        contractualCashflows = contractualCashflows == null ? List.of() : List.copyOf(contractualCashflows);
        tradeEvents = tradeEvents == null ? List.of() : List.copyOf(tradeEvents);
    }

    public static FxDealDetailResponse from(
            FxDealEntity deal,
            List<FxDealLegEntity> legs,
            List<ContractualCashflowEntity> cashflows,
            List<TradeEventEntity> events
    ) {
        return new FxDealDetailResponse(
                deal.getDealId(),
                deal.getDealRef(),
                deal.getProductType(),
                deal.getVersion() == null ? 0L : deal.getVersion(),
                deal.getTradeVersion(),
                deal.getStatus().name(),
                deal.getApprovalMode().name(),
                deal.getLimitCheckStatus().name(),
                FxDealSummaryResponse.MVP_SETTLEMENT_STATUS,
                FxDealSummaryResponse.MVP_ACCOUNTING_STATUS,
                deal.getDeskCode(),
                deal.getBookCode(),
                deal.getCounterpartyCode(),
                deal.getCurrencyPair(),
                deal.getDirection().name(),
                deal.getBaseCurrency(),
                deal.getQuoteCurrency(),
                FxDecimalFormatter.normalizeAmount(deal.getBaseAmount(), deal.getBaseCurrency()),
                FxDecimalFormatter.normalizeRate(deal.getDealRate()),
                FxDecimalFormatter.normalizeAmount(deal.getQuoteAmount(), deal.getQuoteCurrency()),
                FxDecimalFormatter.normalizeRate(deal.getMarketReferenceRate()),
                deal.getTradeDate(),
                deal.getValueDate(),
                deal.getRemarks(),
                deal.getCreatedBy(),
                deal.getCreatedAtUtc(),
                deal.getSubmittedAtUtc(),
                deal.getApprovedBy(),
                deal.getApprovedAtUtc(),
                deal.getRejectedBy(),
                deal.getRejectionReason(),
                deal.getCancelledBy(),
                deal.getCancellationReason(),
                deal.getUpdatedBy(),
                deal.getUpdatedAtUtc(),
                legs.stream().map(FxDealLegResponse::from).toList(),
                cashflows.stream().map(ContractualCashflowResponse::from).toList(),
                events.stream().map(TradeEventResponse::from).toList()
        );
    }
}
