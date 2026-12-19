package com.enterprise.tfx.fxdeal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "fx_deals")
public class FxDealEntity {

    @Id
    @Column(name = "deal_id", nullable = false, updatable = false)
    private UUID dealId;

    @Column(name = "deal_ref", nullable = false, unique = true, updatable = false, length = 32)
    private String dealRef;

    @Column(name = "product_type", nullable = false, updatable = false, length = 16)
    private String productType;

    @Column(name = "trade_version", nullable = false)
    private int tradeVersion;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private TradeLifecycleStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_mode", nullable = false, length = 24)
    private ApprovalMode approvalMode;

    @Enumerated(EnumType.STRING)
    @Column(name = "limit_check_status", nullable = false, length = 24)
    private LimitCheckStatus limitCheckStatus;

    @Column(name = "desk_id", nullable = false)
    private UUID deskId;

    @Column(name = "desk_code", nullable = false, length = 32)
    private String deskCode;

    @Column(name = "book_id", nullable = false)
    private UUID bookId;

    @Column(name = "book_code", nullable = false, length = 32)
    private String bookCode;

    @Column(name = "counterparty_id", nullable = false)
    private UUID counterpartyId;

    @Column(name = "counterparty_code", nullable = false, length = 32)
    private String counterpartyCode;

    @Column(name = "currency_pair", nullable = false, length = 7)
    private String currencyPair;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", nullable = false, length = 8)
    private FxDirection direction;

    @Column(name = "base_currency", nullable = false, length = 3)
    private String baseCurrency;

    @Column(name = "quote_currency", nullable = false, length = 3)
    private String quoteCurrency;

    @Column(name = "base_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal baseAmount;

    @Column(name = "deal_rate", nullable = false, precision = 19, scale = 6)
    private BigDecimal dealRate;

    @Column(name = "quote_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal quoteAmount;

    @Column(name = "market_reference_rate", precision = 19, scale = 6)
    private BigDecimal marketReferenceRate;

    @Column(name = "trade_date", nullable = false)
    private LocalDate tradeDate;

    @Column(name = "value_date", nullable = false)
    private LocalDate valueDate;

    @Column(name = "remarks", length = 500)
    private String remarks;

    @Column(name = "created_by", nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = "created_at_utc", nullable = false, updatable = false)
    private Instant createdAtUtc;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "updated_at_utc", nullable = false)
    private Instant updatedAtUtc;

    @Column(name = "submitted_at_utc")
    private Instant submittedAtUtc;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "approved_at_utc")
    private Instant approvedAtUtc;

    @Column(name = "rejected_by")
    private UUID rejectedBy;

    @Column(name = "rejected_at_utc")
    private Instant rejectedAtUtc;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "cancelled_by")
    private UUID cancelledBy;

    @Column(name = "cancelled_at_utc")
    private Instant cancelledAtUtc;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    protected FxDealEntity() {
    }

    public FxDealEntity(
            UUID dealId,
            String dealRef,
            UUID deskId,
            String deskCode,
            UUID bookId,
            String bookCode,
            UUID counterpartyId,
            String counterpartyCode,
            String currencyPair,
            FxDirection direction,
            String baseCurrency,
            String quoteCurrency,
            BigDecimal baseAmount,
            BigDecimal dealRate,
            BigDecimal quoteAmount,
            BigDecimal marketReferenceRate,
            LocalDate tradeDate,
            LocalDate valueDate,
            String remarks,
            UUID createdBy,
            Instant now
    ) {
        this.dealId = dealId;
        this.dealRef = dealRef;
        this.productType = "FX_SPOT";
        this.tradeVersion = 1;
        this.version = null;
        this.status = TradeLifecycleStatus.DRAFT;
        this.approvalMode = ApprovalMode.MAKER_CHECKER;
        this.limitCheckStatus = LimitCheckStatus.NOT_CHECKED;
        this.deskId = deskId;
        this.deskCode = deskCode;
        this.bookId = bookId;
        this.bookCode = bookCode;
        this.counterpartyId = counterpartyId;
        this.counterpartyCode = counterpartyCode;
        this.currencyPair = currencyPair;
        this.direction = direction;
        this.baseCurrency = baseCurrency;
        this.quoteCurrency = quoteCurrency;
        this.baseAmount = baseAmount;
        this.dealRate = dealRate;
        this.quoteAmount = quoteAmount;
        this.marketReferenceRate = marketReferenceRate;
        this.tradeDate = tradeDate;
        this.valueDate = valueDate;
        this.remarks = remarks;
        this.createdBy = createdBy;
        this.createdAtUtc = now;
        this.updatedBy = createdBy;
        this.updatedAtUtc = now;
    }

    public void updateDraft(
            UUID deskId,
            String deskCode,
            UUID bookId,
            String bookCode,
            UUID counterpartyId,
            String counterpartyCode,
            String currencyPair,
            FxDirection direction,
            String baseCurrency,
            String quoteCurrency,
            BigDecimal baseAmount,
            BigDecimal dealRate,
            BigDecimal quoteAmount,
            BigDecimal marketReferenceRate,
            LocalDate valueDate,
            String remarks,
            UUID updatedBy,
            Instant now
    ) {
        this.deskId = deskId;
        this.deskCode = deskCode;
        this.bookId = bookId;
        this.bookCode = bookCode;
        this.counterpartyId = counterpartyId;
        this.counterpartyCode = counterpartyCode;
        this.currencyPair = currencyPair;
        this.direction = direction;
        this.baseCurrency = baseCurrency;
        this.quoteCurrency = quoteCurrency;
        this.baseAmount = baseAmount;
        this.dealRate = dealRate;
        this.quoteAmount = quoteAmount;
        this.marketReferenceRate = marketReferenceRate;
        this.valueDate = valueDate;
        this.remarks = remarks;
        this.tradeVersion++;
        this.updatedBy = updatedBy;
        this.updatedAtUtc = now;
    }

    public void markPendingApproval(LimitCheckStatus limitCheckStatus, UUID actorId, Instant now) {
        this.status = TradeLifecycleStatus.PENDING_APPROVAL;
        this.approvalMode = ApprovalMode.MAKER_CHECKER;
        this.limitCheckStatus = limitCheckStatus;
        this.submittedAtUtc = now;
        this.approvedBy = null;
        this.approvedAtUtc = null;
        this.updatedBy = actorId;
        this.updatedAtUtc = now;
    }

    public void markAutoBookedStp(LimitCheckStatus limitCheckStatus, UUID actorId, Instant now) {
        this.status = TradeLifecycleStatus.BOOKED;
        this.approvalMode = ApprovalMode.STP_AUTO;
        this.limitCheckStatus = limitCheckStatus;
        this.submittedAtUtc = now;
        this.approvedBy = null;
        this.approvedAtUtc = now;
        this.updatedBy = actorId;
        this.updatedAtUtc = now;
    }

    public void markApproved(UUID checkerId, LimitCheckStatus limitCheckStatus, Instant now) {
        this.status = TradeLifecycleStatus.BOOKED;
        this.approvalMode = ApprovalMode.MAKER_CHECKER;
        this.limitCheckStatus = limitCheckStatus;
        this.approvedBy = checkerId;
        this.approvedAtUtc = now;
        this.updatedBy = checkerId;
        this.updatedAtUtc = now;
    }

    public void markRejected(UUID checkerId, String reason, LimitCheckStatus limitCheckStatus, Instant now) {
        this.status = TradeLifecycleStatus.REJECTED;
        this.limitCheckStatus = limitCheckStatus;
        this.rejectedBy = checkerId;
        this.rejectedAtUtc = now;
        this.rejectionReason = reason;
        this.updatedBy = checkerId;
        this.updatedAtUtc = now;
    }

    public void markCancelled(UUID actorId, String reason, LimitCheckStatus limitCheckStatus, Instant now) {
        this.status = TradeLifecycleStatus.CANCELLED;
        this.limitCheckStatus = limitCheckStatus;
        this.cancelledBy = actorId;
        this.cancelledAtUtc = now;
        this.cancellationReason = reason;
        this.updatedBy = actorId;
        this.updatedAtUtc = now;
    }

    public void touchUpdatedBy(UUID actorId, Instant now) {
        this.updatedBy = actorId;
        this.updatedAtUtc = now;
    }

    public UUID getDealId() { return dealId; }
    public String getDealRef() { return dealRef; }
    public String getProductType() { return productType; }
    public int getTradeVersion() { return tradeVersion; }
    public Long getVersion() { return version; }
    public TradeLifecycleStatus getStatus() { return status; }
    public ApprovalMode getApprovalMode() { return approvalMode; }
    public LimitCheckStatus getLimitCheckStatus() { return limitCheckStatus; }
    public UUID getDeskId() { return deskId; }
    public String getDeskCode() { return deskCode; }
    public UUID getBookId() { return bookId; }
    public String getBookCode() { return bookCode; }
    public UUID getCounterpartyId() { return counterpartyId; }
    public String getCounterpartyCode() { return counterpartyCode; }
    public String getCurrencyPair() { return currencyPair; }
    public FxDirection getDirection() { return direction; }
    public String getBaseCurrency() { return baseCurrency; }
    public String getQuoteCurrency() { return quoteCurrency; }
    public BigDecimal getBaseAmount() { return baseAmount; }
    public BigDecimal getDealRate() { return dealRate; }
    public BigDecimal getQuoteAmount() { return quoteAmount; }
    public BigDecimal getMarketReferenceRate() { return marketReferenceRate; }
    public LocalDate getTradeDate() { return tradeDate; }
    public LocalDate getValueDate() { return valueDate; }
    public String getRemarks() { return remarks; }
    public UUID getCreatedBy() { return createdBy; }
    public Instant getCreatedAtUtc() { return createdAtUtc; }
    public UUID getUpdatedBy() { return updatedBy; }
    public Instant getUpdatedAtUtc() { return updatedAtUtc; }
    public Instant getSubmittedAtUtc() { return submittedAtUtc; }
    public UUID getApprovedBy() { return approvedBy; }
    public Instant getApprovedAtUtc() { return approvedAtUtc; }
    public UUID getRejectedBy() { return rejectedBy; }
    public Instant getRejectedAtUtc() { return rejectedAtUtc; }
    public String getRejectionReason() { return rejectionReason; }
    public UUID getCancelledBy() { return cancelledBy; }
    public Instant getCancelledAtUtc() { return cancelledAtUtc; }
    public String getCancellationReason() { return cancellationReason; }
}
