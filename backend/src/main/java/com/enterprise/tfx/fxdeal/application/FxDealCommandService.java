package com.enterprise.tfx.fxdeal.application;

import com.enterprise.tfx.audit.AuditEventPublisher;
import com.enterprise.tfx.audit.AuditEventRecord;
import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;
import com.enterprise.tfx.common.api.ForbiddenScopeException;
import com.enterprise.tfx.common.api.ResourceNotFoundException;
import com.enterprise.tfx.common.idempotency.IdempotencyActionOutcome;
import com.enterprise.tfx.common.idempotency.IdempotencyExecutionResult;
import com.enterprise.tfx.common.idempotency.IdempotencyService;
import com.enterprise.tfx.common.observability.TraceCorrelationFilter;
import com.enterprise.tfx.common.outbox.OutboxEventPayload;
import com.enterprise.tfx.common.outbox.OutboxEventWriter;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.common.security.DeskScopeGuard;
import com.enterprise.tfx.fxdeal.domain.ApprovalMode;
import com.enterprise.tfx.fxdeal.domain.ContractualCashflowEntity;
import com.enterprise.tfx.fxdeal.domain.FxCalculator;
import com.enterprise.tfx.fxdeal.domain.FxDealEntity;
import com.enterprise.tfx.fxdeal.domain.FxDealErrorCode;
import com.enterprise.tfx.fxdeal.domain.FxDealException;
import com.enterprise.tfx.fxdeal.domain.FxDealLegEntity;
import com.enterprise.tfx.fxdeal.domain.FxDealStateMachine;
import com.enterprise.tfx.fxdeal.domain.FxDirection;
import com.enterprise.tfx.fxdeal.domain.LimitCheckStatus;
import com.enterprise.tfx.fxdeal.domain.PayReceive;
import com.enterprise.tfx.fxdeal.domain.StpPolicyEvaluator;
import com.enterprise.tfx.fxdeal.domain.TradeEventEntity;
import com.enterprise.tfx.fxdeal.domain.TradeLifecycleStatus;
import com.enterprise.tfx.fxdeal.infrastructure.ContractualCashflowRepository;
import com.enterprise.tfx.fxdeal.infrastructure.FxDealLegRepository;
import com.enterprise.tfx.fxdeal.infrastructure.FxDealRepository;
import com.enterprise.tfx.fxdeal.infrastructure.TradeEventRepository;
import com.enterprise.tfx.limit.LimitCheckCommand;
import com.enterprise.tfx.limit.LimitCheckResult;
import com.enterprise.tfx.limit.PreTradeLimitPort;
import com.enterprise.tfx.referencedata.application.BookSpec;
import com.enterprise.tfx.referencedata.application.CounterpartySpec;
import com.enterprise.tfx.referencedata.application.CurrencyPairSpec;
import com.enterprise.tfx.referencedata.application.ReferenceDataQueryService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transactional FX Spot Deal lifecycle command service uniting:
 * - ADR-0003 (Trade lifecycle separation, 4-eyes Maker-Checker default + configurable Book STP)
 * - ADR-0004 (Architecture-ready PreTradeLimitPort returning SKIPPED_MVP in MVP)
 * - ADR-0005 (Transactional Idempotency-Key + Outbox event emission in the same ACID transaction)
 * - ADR-0008 (Strict Desk-scoped Anti-IDOR ownership guard)
 */
@Service
public class FxDealCommandService {

    private static final DateTimeFormatter DEAL_REF_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    private final FxDealRepository dealRepository;
    private final FxDealLegRepository legRepository;
    private final ContractualCashflowRepository cashflowRepository;
    private final TradeEventRepository tradeEventRepository;
    private final ReferenceDataQueryService referenceDataQueryService;
    private final PreTradeLimitPort preTradeLimitPort;
    private final IdempotencyService idempotencyService;
    private final OutboxEventWriter outboxEventWriter;
    private final DeskScopeGuard deskScopeGuard;
    private final AuditEventPublisher auditEventPublisher;
    private final Clock clock;

    private final FxCalculator fxCalculator = new FxCalculator();
    private final FxDealStateMachine stateMachine = new FxDealStateMachine();
    private final StpPolicyEvaluator stpPolicyEvaluator = new StpPolicyEvaluator();

    public FxDealCommandService(
            FxDealRepository dealRepository,
            FxDealLegRepository legRepository,
            ContractualCashflowRepository cashflowRepository,
            TradeEventRepository tradeEventRepository,
            ReferenceDataQueryService referenceDataQueryService,
            PreTradeLimitPort preTradeLimitPort,
            IdempotencyService idempotencyService,
            OutboxEventWriter outboxEventWriter,
            DeskScopeGuard deskScopeGuard,
            AuditEventPublisher auditEventPublisher,
            Clock clock
    ) {
        this.dealRepository = dealRepository;
        this.legRepository = legRepository;
        this.cashflowRepository = cashflowRepository;
        this.tradeEventRepository = tradeEventRepository;
        this.referenceDataQueryService = referenceDataQueryService;
        this.preTradeLimitPort = preTradeLimitPort;
        this.idempotencyService = idempotencyService;
        this.outboxEventWriter = outboxEventWriter;
        this.deskScopeGuard = deskScopeGuard;
        this.auditEventPublisher = auditEventPublisher;
        this.clock = clock;
    }

    @Transactional
    public IdempotencyExecutionResult<FxDealDetailResponse> createDeal(
            AuthenticatedUser actor,
            String idempotencyKey,
            CreateFxDealCommand command
    ) {
        return idempotencyService.execute(
                idempotencyKey,
                "POST /api/v1/fx-deals",
                actor.userId(),
                command,
                FxDealDetailResponse.class,
                () -> {
                    FxDealDetailResponse created = doCreateDeal(actor, command);
                    return IdempotencyActionOutcome.created(created, "/api/v1/fx-deals/" + created.dealId());
                }
        );
    }

    @Transactional
    public FxDealDetailResponse updateDeal(
            AuthenticatedUser actor,
            UUID dealId,
            UpdateFxDealCommand command
    ) {
        FxDealEntity deal = loadDealOrThrow(dealId);
        enforceDeskScopeOrAudit(actor, deal.getDeskId(), dealId, "FX_DEAL_UPDATE_DENIED_DESK_SCOPE");
        stateMachine.requireCanEdit(deal.getStatus());
        enforceOptimisticLock(deal, command.expectedVersion());

        BookSpec book = referenceDataQueryService.getActiveBookSpec(command.bookId());
        enforceDeskScopeOrAudit(actor, book.deskId(), dealId, "FX_DEAL_UPDATE_DENIED_DESK_SCOPE");

        CounterpartySpec counterparty = referenceDataQueryService.getActiveCounterpartySpec(command.counterpartyId());
        CurrencyPairSpec pair = referenceDataQueryService.getActiveCurrencyPairSpec(command.currencyPair());

        referenceDataQueryService.validateSpotValueDate(
                pair.baseCurrency(), pair.quoteCurrency(), deal.getTradeDate(), command.valueDate()
        );

        BigDecimal baseAmount = fxCalculator.normalizeAndValidateBaseAmount(command.baseAmount(), pair.baseDecimalScale());
        BigDecimal dealRate = fxCalculator.normalizeAndValidateDealRate(
                command.dealRate(), pair.rateScale(), pair.marketReferenceRate(), pair.maxToleranceBps()
        );
        BigDecimal quoteAmount = fxCalculator.calculateQuoteAmount(baseAmount, dealRate, pair.quoteDecimalScale());

        Instant now = clock.instant();
        String traceId = currentTraceId();

        deal.updateDraft(
                book.deskId(),
                book.deskCode(),
                book.bookId(),
                book.code(),
                counterparty.counterpartyId(),
                counterparty.code(),
                pair.symbol(),
                command.direction(),
                pair.baseCurrency(),
                pair.quoteCurrency(),
                baseAmount,
                dealRate,
                quoteAmount,
                pair.marketReferenceRate(),
                command.valueDate(),
                normalizeRemarks(command.remarks()),
                actor.userId(),
                now
        );

        FxDealEntity saved = dealRepository.saveAndFlush(deal);
        legRepository.deleteByDealId(dealId);
        legRepository.flush();
        List<FxDealLegEntity> legs = buildAndSaveLegs(saved);

        TradeEventEntity event = appendTradeEvent(
                saved, "DEAL_UPDATED", TradeLifecycleStatus.DRAFT.name(),
                TradeLifecycleStatus.DRAFT.name(), actor.userId(), null, traceId, now
        );
        List<TradeEventEntity> allEvents = tradeEventRepository.findByDealIdOrderByOccurredAtUtcAsc(dealId);
        if (allEvents.isEmpty()) {
            allEvents = List.of(event);
        }

        publishAudit(actor, "DEAL_UPDATED", saved, Map.of(
                "dealRef", saved.getDealRef(),
                "tradeVersion", saved.getTradeVersion(),
                "currencyPair", saved.getCurrencyPair(),
                "direction", saved.getDirection().name(),
                "baseAmount", saved.getBaseAmount().toPlainString(),
                "dealRate", saved.getDealRate().toPlainString(),
                "quoteAmount", saved.getQuoteAmount().toPlainString(),
                "valueDate", saved.getValueDate().toString()
        ), now, traceId);

        writeOutbox(saved, "FxDealUpdated", now, null);

        return FxDealDetailResponse.from(saved, legs, List.of(), allEvents);
    }

    @Transactional
    public IdempotencyExecutionResult<FxDealDetailResponse> submitDeal(
            AuthenticatedUser actor,
            UUID dealId,
            String idempotencyKey,
            long expectedVersion,
            String reason
    ) {
        Map<String, Object> hashPayload = new LinkedHashMap<>();
        hashPayload.put("dealId", dealId.toString());
        hashPayload.put("expectedVersion", expectedVersion);
        hashPayload.put("reason", normalizeRemarks(reason));

        return idempotencyService.execute(
                idempotencyKey,
                "POST /api/v1/fx-deals/" + dealId + "/submit",
                actor.userId(),
                hashPayload,
                FxDealDetailResponse.class,
                () -> IdempotencyActionOutcome.ok(doSubmitDeal(actor, dealId, expectedVersion, reason))
        );
    }

    @Transactional
    public IdempotencyExecutionResult<FxDealDetailResponse> approveDeal(
            AuthenticatedUser actor,
            UUID dealId,
            String idempotencyKey,
            long expectedVersion,
            String reason
    ) {
        Map<String, Object> hashPayload = new LinkedHashMap<>();
        hashPayload.put("dealId", dealId.toString());
        hashPayload.put("expectedVersion", expectedVersion);
        hashPayload.put("reason", normalizeRemarks(reason));

        return idempotencyService.execute(
                idempotencyKey,
                "POST /api/v1/fx-deals/" + dealId + "/approve",
                actor.userId(),
                hashPayload,
                FxDealDetailResponse.class,
                () -> IdempotencyActionOutcome.ok(doApproveDeal(actor, dealId, expectedVersion, reason))
        );
    }

    @Transactional
    public IdempotencyExecutionResult<FxDealDetailResponse> rejectDeal(
            AuthenticatedUser actor,
            UUID dealId,
            String idempotencyKey,
            long expectedVersion,
            String reason
    ) {
        Map<String, Object> hashPayload = new LinkedHashMap<>();
        hashPayload.put("dealId", dealId.toString());
        hashPayload.put("expectedVersion", expectedVersion);
        hashPayload.put("reason", normalizeRequiredReason(reason));

        return idempotencyService.execute(
                idempotencyKey,
                "POST /api/v1/fx-deals/" + dealId + "/reject",
                actor.userId(),
                hashPayload,
                FxDealDetailResponse.class,
                () -> IdempotencyActionOutcome.ok(doRejectDeal(actor, dealId, expectedVersion, reason))
        );
    }

    @Transactional
    public IdempotencyExecutionResult<FxDealDetailResponse> cancelDeal(
            AuthenticatedUser actor,
            UUID dealId,
            String idempotencyKey,
            long expectedVersion,
            String reason
    ) {
        Map<String, Object> hashPayload = new LinkedHashMap<>();
        hashPayload.put("dealId", dealId.toString());
        hashPayload.put("expectedVersion", expectedVersion);
        hashPayload.put("reason", normalizeRequiredReason(reason));

        return idempotencyService.execute(
                idempotencyKey,
                "POST /api/v1/fx-deals/" + dealId + "/cancel",
                actor.userId(),
                hashPayload,
                FxDealDetailResponse.class,
                () -> IdempotencyActionOutcome.ok(doCancelDeal(actor, dealId, expectedVersion, reason))
        );
    }

    private FxDealDetailResponse doCreateDeal(AuthenticatedUser actor, CreateFxDealCommand command) {
        BookSpec book = referenceDataQueryService.getActiveBookSpec(command.bookId());
        enforceDeskScopeOrAudit(actor, book.deskId(), book.bookId(), "FX_DEAL_CREATE_DENIED_DESK_SCOPE");

        CounterpartySpec counterparty = referenceDataQueryService.getActiveCounterpartySpec(command.counterpartyId());
        CurrencyPairSpec pair = referenceDataQueryService.getActiveCurrencyPairSpec(command.currencyPair());

        Instant now = clock.instant();
        LocalDate tradeDate = LocalDate.now(clock.withZone(ReferenceDataQueryService.BUSINESS_TIME_ZONE));
        referenceDataQueryService.validateSpotValueDate(
                pair.baseCurrency(), pair.quoteCurrency(), tradeDate, command.valueDate()
        );

        BigDecimal baseAmount = fxCalculator.normalizeAndValidateBaseAmount(command.baseAmount(), pair.baseDecimalScale());
        BigDecimal dealRate = fxCalculator.normalizeAndValidateDealRate(
                command.dealRate(), pair.rateScale(), pair.marketReferenceRate(), pair.maxToleranceBps()
        );
        BigDecimal quoteAmount = fxCalculator.calculateQuoteAmount(baseAmount, dealRate, pair.quoteDecimalScale());

        UUID dealId = UUID.randomUUID();
        long seq = dealRepository.nextDealRefSequence();
        String dealRef = "FXS-" + DEAL_REF_DATE.format(tradeDate) + "-" + String.format("%06d", seq);
        String traceId = currentTraceId();

        FxDealEntity deal = new FxDealEntity(
                dealId,
                dealRef,
                book.deskId(),
                book.deskCode(),
                book.bookId(),
                book.code(),
                counterparty.counterpartyId(),
                counterparty.code(),
                pair.symbol(),
                command.direction(),
                pair.baseCurrency(),
                pair.quoteCurrency(),
                baseAmount,
                dealRate,
                quoteAmount,
                pair.marketReferenceRate(),
                tradeDate,
                command.valueDate(),
                normalizeRemarks(command.remarks()),
                actor.userId(),
                now
        );

        FxDealEntity saved = dealRepository.saveAndFlush(deal);
        List<FxDealLegEntity> legs = buildAndSaveLegs(saved);
        TradeEventEntity event = appendTradeEvent(
                saved, "DEAL_CREATED", null, TradeLifecycleStatus.DRAFT.name(), actor.userId(), null, traceId, now
        );

        publishAudit(actor, "DEAL_CREATED", saved, Map.of(
                "dealRef", saved.getDealRef(),
                "deskCode", saved.getDeskCode(),
                "bookCode", saved.getBookCode(),
                "currencyPair", saved.getCurrencyPair(),
                "direction", saved.getDirection().name(),
                "baseAmount", saved.getBaseAmount().toPlainString(),
                "dealRate", saved.getDealRate().toPlainString(),
                "quoteAmount", saved.getQuoteAmount().toPlainString(),
                "valueDate", saved.getValueDate().toString()
        ), now, traceId);

        writeOutbox(saved, "FxDealCreated", now, null);

        return FxDealDetailResponse.from(saved, legs, List.of(), List.of(event));
    }

    private FxDealDetailResponse doSubmitDeal(
            AuthenticatedUser actor,
            UUID dealId,
            long expectedVersion,
            String reason
    ) {
        FxDealEntity deal = loadDealOrThrow(dealId);
        enforceDeskScopeOrAudit(actor, deal.getDeskId(), dealId, "FX_DEAL_SUBMIT_DENIED_DESK_SCOPE");
        stateMachine.requireCanSubmit(deal.getStatus());
        enforceOptimisticLock(deal, expectedVersion);

        // Re-validate active reference data, value date, and rate tolerance against live state
        BookSpec book = referenceDataQueryService.getActiveBookSpec(deal.getBookId());
        referenceDataQueryService.getActiveCounterpartySpec(deal.getCounterpartyId());
        CurrencyPairSpec pair = referenceDataQueryService.getActiveCurrencyPairSpec(deal.getCurrencyPair());
        referenceDataQueryService.validateSpotValueDate(
                pair.baseCurrency(), pair.quoteCurrency(), deal.getTradeDate(), deal.getValueDate()
        );
        fxCalculator.normalizeAndValidateDealRate(
                deal.getDealRate(), pair.rateScale(), pair.marketReferenceRate(), pair.maxToleranceBps()
        );

        LimitCheckResult reserveResult = preTradeLimitPort.checkAndReserve(new LimitCheckCommand(
                deal.getDealId(),
                deal.getCounterpartyId(),
                deal.getProductType(),
                deal.getBaseCurrency(),
                deal.getBaseAmount(),
                deal.getTradeDate()
        ));
        LimitCheckStatus limitStatus = mapAndEnforceLimitDecision(reserveResult);

        Optional<BigDecimal> baseToVnd = referenceDataQueryService.findActiveVndReferenceRate(deal.getBaseCurrency());
        Optional<BigDecimal> quoteToVnd = referenceDataQueryService.findActiveVndReferenceRate(deal.getQuoteCurrency());
        StpPolicyEvaluator.EvaluationResult stpEval = stpPolicyEvaluator.evaluate(
                book.stpEnabled(),
                book.stpMaxAmountVnd(),
                deal.getBaseCurrency(),
                deal.getQuoteCurrency(),
                deal.getBaseAmount(),
                deal.getQuoteAmount(),
                baseToVnd,
                quoteToVnd
        );

        Instant now = clock.instant();
        String traceId = currentTraceId();
        String normalizedReason = normalizeRemarks(reason);

        List<ContractualCashflowEntity> cashflows;
        String eventType;
        String outboxEventType;

        if (stpEval.isAutoStp()) {
            LimitCheckResult consumeResult = preTradeLimitPort.consume(deal.getDealId());
            limitStatus = mapAndEnforceLimitDecision(consumeResult);
            deal.markAutoBookedStp(limitStatus, actor.userId(), now);
            FxDealEntity saved = dealRepository.saveAndFlush(deal);
            cashflows = buildAndSaveCashflows(saved, now);
            eventType = "DEAL_AUTO_BOOKED_STP";
            outboxEventType = "FxDealBooked";
            appendTradeEvent(
                    saved, eventType, TradeLifecycleStatus.DRAFT.name(),
                    TradeLifecycleStatus.BOOKED.name(), actor.userId(),
                    normalizedReason != null ? normalizedReason : stpEval.rationale(), traceId, now
            );
            Map<String, Object> diff = new LinkedHashMap<>();
            diff.put("dealRef", saved.getDealRef());
            diff.put("approvalMode", ApprovalMode.STP_AUTO.name());
            diff.put("limitCheckStatus", limitStatus.name());
            diff.put("stpRationale", stpEval.rationale());
            if (stpEval.vndEquivalentExposure() != null) {
                diff.put("vndEquivalentExposure", stpEval.vndEquivalentExposure().toPlainString());
            }
            publishAudit(actor, eventType, saved, diff, now, traceId);
            writeOutbox(saved, outboxEventType, now, stpEval.rationale());
            return buildDetailResponse(saved, cashflows);
        } else {
            deal.markPendingApproval(limitStatus, actor.userId(), now);
            FxDealEntity saved = dealRepository.saveAndFlush(deal);
            cashflows = List.of();
            eventType = "DEAL_SUBMITTED";
            outboxEventType = "FxDealSubmitted";
            appendTradeEvent(
                    saved, eventType, TradeLifecycleStatus.DRAFT.name(),
                    TradeLifecycleStatus.PENDING_APPROVAL.name(), actor.userId(),
                    normalizedReason, traceId, now
            );
            publishAudit(actor, eventType, saved, Map.of(
                    "dealRef", saved.getDealRef(),
                    "approvalMode", ApprovalMode.MAKER_CHECKER.name(),
                    "limitCheckStatus", limitStatus.name(),
                    "stpRationale", stpEval.rationale()
            ), now, traceId);
            writeOutbox(saved, outboxEventType, now, normalizedReason);
            return buildDetailResponse(saved, cashflows);
        }
    }

    private FxDealDetailResponse doApproveDeal(
            AuthenticatedUser actor,
            UUID dealId,
            long expectedVersion,
            String reason
    ) {
        FxDealEntity deal = loadDealOrThrow(dealId);
        enforceDeskScopeOrAudit(actor, deal.getDeskId(), dealId, "FX_DEAL_APPROVE_DENIED_DESK_SCOPE");
        stateMachine.requireCanApprove(deal.getStatus());
        enforceOptimisticLock(deal, expectedVersion);

        if (deal.getCreatedBy().equals(actor.userId())
                || (deal.getUpdatedBy() != null && deal.getUpdatedBy().equals(actor.userId()))) {
            publishDeniedAudit(actor, "FX_DEAL_SELF_APPROVAL_DENIED", dealId, Map.of(
                    "dealRef", deal.getDealRef(),
                    "reason", "Maker or last modifier cannot approve their own FX Spot deal (BR-SOD-01)"
            ));
            throw new FxDealException(
                    DomainErrorCategory.FORBIDDEN,
                    FxDealErrorCode.MAKER_CHECKER_VIOLATION,
                    "4-eyes Maker-Checker violation: creator or last modifier cannot approve their own FX Spot deal."
            );
        }

        // Re-validate active reference data and desk alignment before booking
        BookSpec book = referenceDataQueryService.getActiveBookSpec(deal.getBookId());
        if (!deal.getDeskId().equals(book.deskId())) {
            throw new FxDealException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    FxDealErrorCode.BUSINESS_RULE_VIOLATION,
                    "Deal desk no longer matches the active book desk."
            );
        }
        referenceDataQueryService.getActiveCounterpartySpec(deal.getCounterpartyId());
        CurrencyPairSpec pair = referenceDataQueryService.getActiveCurrencyPairSpec(deal.getCurrencyPair());
        referenceDataQueryService.validateSpotValueDate(
                pair.baseCurrency(), pair.quoteCurrency(), deal.getTradeDate(), deal.getValueDate()
        );
        fxCalculator.normalizeAndValidateDealRate(
                deal.getDealRate(), pair.rateScale(), pair.marketReferenceRate(), pair.maxToleranceBps()
        );

        LimitCheckStatus limitStatus = deal.getLimitCheckStatus();
        if (limitStatus == LimitCheckStatus.RESERVED) {
            LimitCheckResult consumeResult = preTradeLimitPort.consume(deal.getDealId());
            limitStatus = mapAndEnforceLimitDecision(consumeResult);
        }

        Instant now = clock.instant();
        String traceId = currentTraceId();
        deal.markApproved(actor.userId(), limitStatus, now);
        // Maker-Swap fix: set updatedBy to checker (actor.userId())
        deal.touchUpdatedBy(actor.userId(), now);
        FxDealEntity saved = dealRepository.saveAndFlush(deal);

        List<ContractualCashflowEntity> cashflows = buildAndSaveCashflows(saved, now);
        appendTradeEvent(
                saved, "DEAL_APPROVED", TradeLifecycleStatus.PENDING_APPROVAL.name(),
                TradeLifecycleStatus.BOOKED.name(), actor.userId(), normalizeRemarks(reason), traceId, now
        );

        publishAudit(actor, "DEAL_APPROVED", saved, Map.of(
                "dealRef", saved.getDealRef(),
                "approvalMode", ApprovalMode.MAKER_CHECKER.name(),
                "limitCheckStatus", limitStatus.name(),
                "createdBy", saved.getCreatedBy().toString(),
                "approvedBy", actor.userId().toString()
        ), now, traceId);

        writeOutbox(saved, "FxDealBooked", now, normalizeRemarks(reason));
        return buildDetailResponse(saved, cashflows);
    }

    private FxDealDetailResponse doRejectDeal(
            AuthenticatedUser actor,
            UUID dealId,
            long expectedVersion,
            String reason
    ) {
        FxDealEntity deal = loadDealOrThrow(dealId);
        enforceDeskScopeOrAudit(actor, deal.getDeskId(), dealId, "FX_DEAL_REJECT_DENIED_DESK_SCOPE");
        stateMachine.requireCanReject(deal.getStatus());
        enforceOptimisticLock(deal, expectedVersion);

        if (deal.getCreatedBy().equals(actor.userId())
                || (deal.getUpdatedBy() != null && deal.getUpdatedBy().equals(actor.userId()))) {
            publishDeniedAudit(actor, "FX_DEAL_SELF_REJECT_DENIED", dealId, Map.of(
                    "dealRef", deal.getDealRef(),
                    "reason", "Maker or last modifier cannot reject their own PENDING_APPROVAL deal under 4-eyes"
            ));
            throw new FxDealException(
                    DomainErrorCategory.FORBIDDEN,
                    FxDealErrorCode.MAKER_CHECKER_VIOLATION,
                    "4-eyes Maker-Checker violation: creator or last modifier cannot reject their own deal; use cancel instead."
            );
        }

        String normalizedReason = normalizeRequiredReason(reason);
        LimitCheckStatus limitStatus = deal.getLimitCheckStatus();
        if (limitStatus == LimitCheckStatus.RESERVED) {
            LimitCheckResult releaseResult = preTradeLimitPort.release(deal.getDealId());
            limitStatus = mapAndEnforceLimitDecision(releaseResult);
        }

        Instant now = clock.instant();
        String traceId = currentTraceId();
        deal.markRejected(actor.userId(), normalizedReason, limitStatus, now);
        FxDealEntity saved = dealRepository.saveAndFlush(deal);

        appendTradeEvent(
                saved, "DEAL_REJECTED", TradeLifecycleStatus.PENDING_APPROVAL.name(),
                TradeLifecycleStatus.REJECTED.name(), actor.userId(), normalizedReason, traceId, now
        );

        publishAudit(actor, "DEAL_REJECTED", saved, Map.of(
                "dealRef", saved.getDealRef(),
                "reason", normalizedReason,
                "limitCheckStatus", limitStatus.name()
        ), now, traceId);

        writeOutbox(saved, "FxDealRejected", now, normalizedReason);
        return buildDetailResponse(saved, List.of());
    }

    private FxDealDetailResponse doCancelDeal(
            AuthenticatedUser actor,
            UUID dealId,
            long expectedVersion,
            String reason
    ) {
        FxDealEntity deal = loadDealOrThrow(dealId);
        enforceDeskScopeOrAudit(actor, deal.getDeskId(), dealId, "FX_DEAL_CANCEL_DENIED_DESK_SCOPE");
        TradeLifecycleStatus previousStatus = deal.getStatus();
        stateMachine.requireCanCancel(previousStatus);
        enforceOptimisticLock(deal, expectedVersion);

        if (previousStatus == TradeLifecycleStatus.BOOKED) {
            if (!actor.hasAuthority("FX_DEAL_CANCEL_BOOKED")) {
                publishDeniedAudit(actor, "FX_DEAL_CANCEL_BOOKED_DENIED", dealId, Map.of(
                        "dealRef", deal.getDealRef(),
                        "reason", "FX_DEAL_CANCEL_BOOKED authority required to cancel a BOOKED deal"
                ));
                throw new AccessDeniedException("FX_DEAL_CANCEL_BOOKED authority is required to cancel a BOOKED deal.");
            }
        } else if (!actor.hasAuthority("FX_DEAL_CANCEL")) {
            throw new AccessDeniedException("FX_DEAL_CANCEL authority is required to cancel a pre-booked deal.");
        }

        String normalizedReason = normalizeRequiredReason(reason);
        LimitCheckStatus limitStatus = deal.getLimitCheckStatus();
        if ((previousStatus == TradeLifecycleStatus.PENDING_APPROVAL || previousStatus == TradeLifecycleStatus.BOOKED)
                && (limitStatus == LimitCheckStatus.RESERVED || limitStatus == LimitCheckStatus.CONSUMED)) {
            LimitCheckResult releaseResult = preTradeLimitPort.release(deal.getDealId());
            limitStatus = mapAndEnforceLimitDecision(releaseResult);
        }

        Instant now = clock.instant();
        String traceId = currentTraceId();
        deal.markCancelled(actor.userId(), normalizedReason, limitStatus, now);
        FxDealEntity saved = dealRepository.saveAndFlush(deal);

        List<ContractualCashflowEntity> cashflows =
                cashflowRepository.findByDealIdOrderByDirectionDescCurrencyAsc(dealId);
        if (!cashflows.isEmpty()) {
            cashflows.forEach(cf -> cf.markCancelled(now));
            cashflowRepository.saveAll(cashflows);
        }

        appendTradeEvent(
                saved, "DEAL_CANCELLED", previousStatus.name(),
                TradeLifecycleStatus.CANCELLED.name(), actor.userId(), normalizedReason, traceId, now
        );

        publishAudit(actor, "DEAL_CANCELLED", saved, Map.of(
                "dealRef", saved.getDealRef(),
                "fromStatus", previousStatus.name(),
                "reason", normalizedReason,
                "cancelledCashflowsCount", cashflows.size(),
                "limitCheckStatus", limitStatus.name()
        ), now, traceId);

        writeOutbox(saved, "FxDealCancelled", now, normalizedReason);
        return buildDetailResponse(saved, cashflows);
    }

    private FxDealEntity loadDealOrThrow(UUID dealId) {
        return dealRepository.findById(dealId)
                .orElseThrow(() -> new ResourceNotFoundException("FX Spot deal not found: " + dealId));
    }

    private void enforceDeskScopeOrAudit(AuthenticatedUser actor, UUID deskId, UUID resourceId, String auditAction) {
        try {
            deskScopeGuard.requireDeskAccess(actor, deskId);
        } catch (ForbiddenScopeException ex) {
            publishDeniedAudit(actor, auditAction, resourceId, Map.of(
                    "targetDeskId", deskId.toString(),
                    "reason", "Cross-desk mutation blocked by DeskScopeGuard"
            ));
            throw ex;
        }
    }

    private static void enforceOptimisticLock(FxDealEntity deal, long expectedVersion) {
        long currentVersion = deal.getVersion() == null ? 0L : deal.getVersion();
        if (!Objects.equals(currentVersion, expectedVersion)) {
            throw new DomainException(
                    DomainErrorCategory.CONFLICT,
                    CommonErrorCode.CONCURRENT_MODIFICATION,
                    "FX Spot deal was modified by another request. Reload and retry."
            );
        }
    }

    private LimitCheckStatus mapAndEnforceLimitDecision(LimitCheckResult result) {
        return switch (result.decision()) {
            case SKIPPED_MVP -> LimitCheckStatus.SKIPPED_MVP;
            case RESERVED, WARNING -> LimitCheckStatus.RESERVED;
            case CONSUMED -> LimitCheckStatus.CONSUMED;
            case RELEASED -> LimitCheckStatus.RELEASED;
            case EXCEEDED -> throw new FxDealException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    FxDealErrorCode.LIMIT_EXCEEDED,
                    result.detail()
            );
            case UNAVAILABLE -> throw new FxDealException(
                    DomainErrorCategory.SERVICE_UNAVAILABLE,
                    FxDealErrorCode.LIMIT_SERVICE_UNAVAILABLE,
                    result.detail()
            );
        };
    }

    private List<FxDealLegEntity> buildAndSaveLegs(FxDealEntity deal) {
        PayReceive basePayReceive = deal.getDirection() == FxDirection.BUY ? PayReceive.RECEIVE : PayReceive.PAY;
        PayReceive quotePayReceive = deal.getDirection() == FxDirection.BUY ? PayReceive.PAY : PayReceive.RECEIVE;

        FxDealLegEntity leg1 = new FxDealLegEntity(
                UUID.randomUUID(), deal.getDealId(), 1, "BASE",
                basePayReceive, deal.getBaseCurrency(), deal.getBaseAmount(), deal.getValueDate()
        );
        FxDealLegEntity leg2 = new FxDealLegEntity(
                UUID.randomUUID(), deal.getDealId(), 2, "QUOTE",
                quotePayReceive, deal.getQuoteCurrency(), deal.getQuoteAmount(), deal.getValueDate()
        );
        List<FxDealLegEntity> legs = List.of(leg1, leg2);
        legRepository.saveAll(legs);
        return legs;
    }

    private List<ContractualCashflowEntity> buildAndSaveCashflows(FxDealEntity deal, Instant now) {
        PayReceive baseDirection = deal.getDirection() == FxDirection.BUY ? PayReceive.RECEIVE : PayReceive.PAY;
        PayReceive quoteDirection = deal.getDirection() == FxDirection.BUY ? PayReceive.PAY : PayReceive.RECEIVE;

        ContractualCashflowEntity baseCf = new ContractualCashflowEntity(
                UUID.randomUUID(), deal.getDealId(), baseDirection,
                deal.getBaseCurrency(), deal.getBaseAmount(), deal.getValueDate(), now
        );
        ContractualCashflowEntity quoteCf = new ContractualCashflowEntity(
                UUID.randomUUID(), deal.getDealId(), quoteDirection,
                deal.getQuoteCurrency(), deal.getQuoteAmount(), deal.getValueDate(), now
        );
        List<ContractualCashflowEntity> cashflows = List.of(baseCf, quoteCf);
        cashflowRepository.saveAll(cashflows);
        return cashflows;
    }

    private TradeEventEntity appendTradeEvent(
            FxDealEntity deal,
            String eventType,
            String fromStatus,
            String toStatus,
            UUID actorId,
            String reason,
            String traceId,
            Instant now
    ) {
        TradeEventEntity event = new TradeEventEntity(
                UUID.randomUUID(),
                deal.getDealId(),
                deal.getTradeVersion(),
                eventType,
                fromStatus,
                toStatus,
                actorId,
                reason,
                traceId,
                now
        );
        tradeEventRepository.save(event);
        return event;
    }

    private void publishAudit(
            AuthenticatedUser actor,
            String action,
            FxDealEntity deal,
            Map<String, Object> diff,
            Instant now,
            String traceId
    ) {
        auditEventPublisher.publish(new AuditEventRecord(
                UUID.randomUUID(),
                now,
                actor.userId().toString(),
                primaryRole(actor),
                action,
                "FX_DEAL",
                deal.getDealId().toString(),
                AuditEventRecord.AuditOutcome.SUCCESS,
                traceId,
                diff
        ));
    }

    private void publishDeniedAudit(
            AuthenticatedUser actor,
            String action,
            UUID resourceId,
            Map<String, Object> diff
    ) {
        auditEventPublisher.publishIndependent(new AuditEventRecord(
                UUID.randomUUID(),
                clock.instant(),
                actor.userId().toString(),
                primaryRole(actor),
                action,
                "FX_DEAL",
                resourceId.toString(),
                AuditEventRecord.AuditOutcome.DENIED,
                currentTraceId(),
                diff
        ));
    }

    private void writeOutbox(FxDealEntity deal, String eventType, Instant now, String reason) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("dealId", deal.getDealId().toString());
        payload.put("dealRef", deal.getDealRef());
        payload.put("tradeVersion", deal.getTradeVersion());
        payload.put("tradeStatus", deal.getStatus().name());
        payload.put("approvalMode", deal.getApprovalMode().name());
        payload.put("limitCheckStatus", deal.getLimitCheckStatus().name());
        payload.put("deskCode", deal.getDeskCode());
        payload.put("bookCode", deal.getBookCode());
        payload.put("counterpartyCode", deal.getCounterpartyCode());
        payload.put("currencyPair", deal.getCurrencyPair());
        payload.put("direction", deal.getDirection().name());
        payload.put("baseAmount", deal.getBaseAmount().toPlainString());
        payload.put("dealRate", deal.getDealRate().toPlainString());
        payload.put("quoteAmount", deal.getQuoteAmount().toPlainString());
        payload.put("tradeDate", deal.getTradeDate().toString());
        payload.put("valueDate", deal.getValueDate().toString());
        payload.put("occurredAtUtc", now.toString());
        if (reason != null) {
            payload.put("reason", reason);
        }
        outboxEventWriter.write(OutboxEventPayload.v1("FX_DEAL", deal.getDealId(), eventType, payload));
    }

    private FxDealDetailResponse buildDetailResponse(
            FxDealEntity deal,
            List<ContractualCashflowEntity> cashflows
    ) {
        List<FxDealLegEntity> legs = legRepository.findByDealIdOrderByLegNumberAsc(deal.getDealId());
        List<TradeEventEntity> events = tradeEventRepository.findByDealIdOrderByOccurredAtUtcAsc(deal.getDealId());
        return FxDealDetailResponse.from(deal, legs, cashflows, events);
    }

    private static String normalizeRemarks(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String normalizeRequiredReason(String raw) {
        String trimmed = normalizeRemarks(raw);
        if (trimmed == null || trimmed.length() < 3) {
            throw new DomainException(
                    DomainErrorCategory.BAD_REQUEST,
                    CommonErrorCode.VALIDATION_ERROR,
                    "A reason of at least 3 characters is required."
            );
        }
        return trimmed;
    }

    private static String primaryRole(AuthenticatedUser actor) {
        return actor.roles().stream().sorted().findFirst().orElse("UNKNOWN");
    }

    private static String currentTraceId() {
        return TraceCorrelationFilter.resolveCurrentTraceId(null);
    }
}
