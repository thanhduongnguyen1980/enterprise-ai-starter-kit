package com.enterprise.tfx.fxdeal.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.enterprise.tfx.audit.AuditEventPublisher;
import com.enterprise.tfx.audit.AuditEventRecord;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.ForbiddenScopeException;
import com.enterprise.tfx.common.idempotency.IdempotencyActionOutcome;
import com.enterprise.tfx.common.api.ResourceNotFoundException;
import com.enterprise.tfx.common.idempotency.IdempotencyExecutionResult;
import com.enterprise.tfx.common.idempotency.IdempotencyService;
import com.enterprise.tfx.common.outbox.OutboxEventPayload;
import com.enterprise.tfx.common.outbox.OutboxEventWriter;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.common.security.DeskScopeGuard;
import com.enterprise.tfx.fxdeal.domain.ContractualCashflowEntity;
import com.enterprise.tfx.fxdeal.domain.FxDealEntity;
import com.enterprise.tfx.fxdeal.domain.FxDealErrorCode;
import com.enterprise.tfx.fxdeal.domain.FxDealException;
import com.enterprise.tfx.fxdeal.domain.FxDirection;
import com.enterprise.tfx.fxdeal.domain.PayReceive;
import com.enterprise.tfx.fxdeal.infrastructure.ContractualCashflowRepository;
import com.enterprise.tfx.fxdeal.infrastructure.FxDealLegRepository;
import com.enterprise.tfx.fxdeal.infrastructure.FxDealRepository;
import com.enterprise.tfx.fxdeal.infrastructure.TradeEventRepository;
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
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;

class FxDealCommandServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-17T03:00:00Z");
    private static final LocalDate TRADE_DATE = LocalDate.of(2026, 12, 17);
    private static final LocalDate VALUE_DATE = LocalDate.of(2026, 12, 21);
    private static final UUID DESK_HCM = UUID.fromString("20000000-0000-4000-8000-000000000001");
    private static final UUID DESK_HN = UUID.fromString("20000000-0000-4000-8000-000000000002");
    private static final UUID BOOK_HCM = UUID.fromString("60000000-0000-4000-8000-000000000001");
    private static final UUID CPTY_VCB = UUID.fromString("70000000-0000-4000-8000-000000000001");
    private static final String IDEMPOTENCY_KEY = "11111111-2222-4333-8444-555555555555";

    private static final AuthenticatedUser TRADER_HCM = new AuthenticatedUser(
            UUID.fromString("30000000-0000-4000-8000-000000000001"),
            "trader_hcm01",
            Set.of("FO_TRADER"),
            Set.of("REF_DATA_READ", "FX_DEAL_READ", "FX_DEAL_CREATE", "FX_DEAL_UPDATE", "FX_DEAL_SUBMIT", "FX_DEAL_CANCEL"),
            Set.of(DESK_HCM)
    );
    private static final AuthenticatedUser SUPERVISOR_HCM = new AuthenticatedUser(
            UUID.fromString("30000000-0000-4000-8000-000000000003"),
            "supervisor_hcm01",
            Set.of("FO_SUPERVISOR"),
            Set.of("REF_DATA_READ", "FX_DEAL_READ", "FX_DEAL_APPROVE", "FX_DEAL_CANCEL", "FX_DEAL_CANCEL_BOOKED"),
            Set.of(DESK_HCM)
    );
    private static final AuthenticatedUser SUPERVISOR_HN = new AuthenticatedUser(
            UUID.fromString("30000000-0000-4000-8000-000000000005"),
            "supervisor_hn01",
            Set.of("FO_SUPERVISOR"),
            Set.of("REF_DATA_READ", "FX_DEAL_READ", "FX_DEAL_APPROVE", "FX_DEAL_CANCEL", "FX_DEAL_CANCEL_BOOKED"),
            Set.of(DESK_HN)
    );

    private FxDealRepository dealRepository;
    private FxDealLegRepository legRepository;
    private ContractualCashflowRepository cashflowRepository;
    private TradeEventRepository tradeEventRepository;
    private ReferenceDataQueryService referenceDataQueryService;
    private PreTradeLimitPort preTradeLimitPort;
    private IdempotencyService idempotencyService;
    private OutboxEventWriter outboxEventWriter;
    private AuditEventPublisher auditEventPublisher;
    private FxDealCommandService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        dealRepository = mock(FxDealRepository.class);
        legRepository = mock(FxDealLegRepository.class);
        cashflowRepository = mock(ContractualCashflowRepository.class);
        tradeEventRepository = mock(TradeEventRepository.class);
        referenceDataQueryService = mock(ReferenceDataQueryService.class);
        preTradeLimitPort = mock(PreTradeLimitPort.class);
        idempotencyService = mock(IdempotencyService.class);
        outboxEventWriter = mock(OutboxEventWriter.class);
        auditEventPublisher = mock(AuditEventPublisher.class);

        when(idempotencyService.execute(anyString(), anyString(), any(), any(), any(), any()))
                .thenAnswer(inv -> {
                    Supplier<IdempotencyActionOutcome<FxDealDetailResponse>> supplier = inv.getArgument(5);
                    IdempotencyActionOutcome<FxDealDetailResponse> out = supplier.get();
                    return IdempotencyExecutionResult.executed(out.statusCode(), out.body(), out.locationHeader());
                });
        when(dealRepository.saveAndFlush(any(FxDealEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(dealRepository.nextDealRefSequence()).thenReturn(1L);
        when(preTradeLimitPort.checkAndReserve(any())).thenReturn(LimitCheckResult.skippedMvp());
        when(preTradeLimitPort.consume(any())).thenReturn(LimitCheckResult.skippedMvp());
        when(preTradeLimitPort.release(any())).thenReturn(LimitCheckResult.skippedMvp());

        when(referenceDataQueryService.getActiveBookSpec(BOOK_HCM)).thenReturn(new BookSpec(
                BOOK_HCM, DESK_HCM, "FX_HCM", "HCM_SPOT_01", "HCM Spot", "VND", false, null
        ));
        when(referenceDataQueryService.getActiveCounterpartySpec(CPTY_VCB)).thenReturn(new CounterpartySpec(
                CPTY_VCB, "CPTY_VCB", "Vietcombank", "BANK"
        ));
        when(referenceDataQueryService.getActiveCurrencyPairSpec("USD/VND")).thenReturn(new CurrencyPairSpec(
                UUID.randomUUID(), "USD/VND", "USD", "VND", 2, 0, 2, 6, new BigDecimal("25400.000000"), 200
        ));
        when(referenceDataQueryService.findActiveVndReferenceRate("VND")).thenReturn(Optional.of(BigDecimal.ONE));
        when(referenceDataQueryService.findActiveVndReferenceRate("USD")).thenReturn(Optional.of(new BigDecimal("25400.000000")));

        service = new FxDealCommandService(
                dealRepository,
                legRepository,
                cashflowRepository,
                tradeEventRepository,
                referenceDataQueryService,
                preTradeLimitPort,
                idempotencyService,
                outboxEventWriter,
                new DeskScopeGuard(),
                auditEventPublisher,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void createsDraftDealWithTwoLegsOutboxEventAndAuditTrail() {
        CreateFxDealCommand cmd = new CreateFxDealCommand(
                BOOK_HCM, CPTY_VCB, "USD/VND", FxDirection.BUY,
                new BigDecimal("1000000.00"), new BigDecimal("25000.000000"), VALUE_DATE, "Spot hedge"
        );

        IdempotencyExecutionResult<FxDealDetailResponse> result =
                service.createDeal(TRADER_HCM, IDEMPOTENCY_KEY, cmd);

        assertThat(result.statusCode()).isEqualTo(201);
        assertThat(result.body().dealRef()).isEqualTo("FXS-20261217-000001");
        assertThat(result.body().tradeStatus()).isEqualTo("DRAFT");
        assertThat(result.body().quoteAmount()).isEqualTo("25000000000");
        assertThat(result.body().settlementStatus()).isEqualTo("NOT_INITIATED");
        assertThat(result.body().accountingStatus()).isEqualTo("NOT_GENERATED");
        assertThat(result.body().legs()).hasSize(2);
        assertThat(result.body().legs().get(0).payReceive()).isEqualTo("RECEIVE");
        assertThat(result.body().legs().get(1).payReceive()).isEqualTo("PAY");

        verify(outboxEventWriter).write(any(OutboxEventPayload.class));
        verify(auditEventPublisher).publish(any(AuditEventRecord.class));
    }

    @Test
    void submitsFor4EyesWhenStpDisabledAndApprovesWithTwoContractualCashflows() {
        FxDealEntity deal = sampleDraftDeal();
        when(dealRepository.findById(deal.getDealId())).thenReturn(Optional.of(deal));
        when(legRepository.findByDealIdOrderByLegNumberAsc(deal.getDealId())).thenReturn(List.of());
        when(tradeEventRepository.findByDealIdOrderByOccurredAtUtcAsc(deal.getDealId())).thenReturn(List.of());

        var submitted = service.submitDeal(TRADER_HCM, deal.getDealId(), IDEMPOTENCY_KEY, 0L, null);
        assertThat(submitted.body().tradeStatus()).isEqualTo("PENDING_APPROVAL");
        assertThat(submitted.body().approvalMode()).isEqualTo("MAKER_CHECKER");
        assertThat(submitted.body().limitCheckStatus()).isEqualTo("SKIPPED_MVP");
        assertThat(submitted.body().contractualCashflows()).isEmpty();

        var approved = service.approveDeal(SUPERVISOR_HCM, deal.getDealId(), "22222222-2222-4333-8444-555555555555", 0L, "Verified");
        assertThat(approved.body().tradeStatus()).isEqualTo("BOOKED");
        assertThat(approved.body().approvalMode()).isEqualTo("MAKER_CHECKER");
        assertThat(approved.body().approvedBy()).isEqualTo(SUPERVISOR_HCM.userId());
        assertThat(approved.body().contractualCashflows()).hasSize(2);

        ArgumentCaptor<OutboxEventPayload> outboxCaptor = ArgumentCaptor.forClass(OutboxEventPayload.class);
        verify(outboxEventWriter, org.mockito.Mockito.times(2)).write(outboxCaptor.capture());
        assertThat(outboxCaptor.getAllValues())
                .extracting(OutboxEventPayload::eventType)
                .containsExactly("FxDealSubmitted", "FxDealBooked");
    }

    @Test
    void autoBooksViaStpWhenBookStpEnabledAndWithinVndThreshold() {
        when(referenceDataQueryService.getActiveBookSpec(BOOK_HCM)).thenReturn(new BookSpec(
                BOOK_HCM, DESK_HCM, "FX_HCM", "HCM_SPOT_01", "HCM Spot", "VND", true, new BigDecimal("5000000000")
        ));
        FxDealEntity smallDeal = new FxDealEntity(
                UUID.randomUUID(), "FXS-20261217-000002", DESK_HCM, "FX_HCM", BOOK_HCM, "HCM_SPOT_01",
                CPTY_VCB, "CPTY_VCB", "USD/VND", FxDirection.BUY, "USD", "VND",
                new BigDecimal("100000.00"), new BigDecimal("25000.000000"), new BigDecimal("2500000000"),
                new BigDecimal("25400.000000"), TRADE_DATE, VALUE_DATE, null, TRADER_HCM.userId(), NOW
        );
        when(dealRepository.findById(smallDeal.getDealId())).thenReturn(Optional.of(smallDeal));
        when(legRepository.findByDealIdOrderByLegNumberAsc(smallDeal.getDealId())).thenReturn(List.of());
        when(tradeEventRepository.findByDealIdOrderByOccurredAtUtcAsc(smallDeal.getDealId())).thenReturn(List.of());

        var result = service.submitDeal(TRADER_HCM, smallDeal.getDealId(), IDEMPOTENCY_KEY, 0L, null);
        assertThat(result.body().tradeStatus()).isEqualTo("BOOKED");
        assertThat(result.body().approvalMode()).isEqualTo("STP_AUTO");
        assertThat(result.body().approvedBy()).isNull();
        assertThat(result.body().contractualCashflows()).hasSize(2);
    }

    @Test
    void enforcesMakerCheckerSelfApprovalBlockAndCrossDeskAntiIdorWithDeniedAudit() {
        FxDealEntity deal = sampleDraftDeal();
        deal.markPendingApproval(com.enterprise.tfx.fxdeal.domain.LimitCheckStatus.SKIPPED_MVP, TRADER_HCM.userId(), NOW);
        when(dealRepository.findById(deal.getDealId())).thenReturn(Optional.of(deal));

        // 1. Self-approval blocked with 403 MAKER_CHECKER_VIOLATION + DENIED audit
        assertThatThrownBy(() -> service.approveDeal(TRADER_HCM, deal.getDealId(), IDEMPOTENCY_KEY, 0L, null))
                .isInstanceOf(FxDealException.class)
                .satisfies(ex -> {
                    FxDealException fde = (FxDealException) ex;
                    assertThat(fde.getCategory()).isEqualTo(DomainErrorCategory.FORBIDDEN);
                    assertThat(fde.getErrorCode()).isEqualTo(FxDealErrorCode.MAKER_CHECKER_VIOLATION);
                });

        // 2. Cross-desk approval blocked with 403 FORBIDDEN_DESK_SCOPE + DENIED audit
        assertThatThrownBy(() -> service.approveDeal(SUPERVISOR_HN, deal.getDealId(), IDEMPOTENCY_KEY, 0L, null))
                .isInstanceOf(ForbiddenScopeException.class);

        verify(auditEventPublisher, org.mockito.Mockito.times(2)).publishIndependent(any(AuditEventRecord.class));
    }

    @Test
    void requiresFxDealCancelBookedForBookedDealsAndCancelsContractualCashflows() {
        FxDealEntity deal = sampleDraftDeal();
        deal.markApproved(SUPERVISOR_HCM.userId(), com.enterprise.tfx.fxdeal.domain.LimitCheckStatus.SKIPPED_MVP, NOW);
        ContractualCashflowEntity cf1 = new ContractualCashflowEntity(
                UUID.randomUUID(), deal.getDealId(), PayReceive.RECEIVE, "USD", new BigDecimal("1000000.00"), VALUE_DATE, NOW
        );
        ContractualCashflowEntity cf2 = new ContractualCashflowEntity(
                UUID.randomUUID(), deal.getDealId(), PayReceive.PAY, "VND", new BigDecimal("25000000000"), VALUE_DATE, NOW
        );

        when(dealRepository.findById(deal.getDealId())).thenReturn(Optional.of(deal));
        when(cashflowRepository.findByDealIdOrderByDirectionDescCurrencyAsc(deal.getDealId())).thenReturn(List.of(cf1, cf2));
        when(legRepository.findByDealIdOrderByLegNumberAsc(deal.getDealId())).thenReturn(List.of());
        when(tradeEventRepository.findByDealIdOrderByOccurredAtUtcAsc(deal.getDealId())).thenReturn(List.of());

        // Trader lacks FX_DEAL_CANCEL_BOOKED -> AccessDeniedException
        assertThatThrownBy(() -> service.cancelDeal(TRADER_HCM, deal.getDealId(), IDEMPOTENCY_KEY, 0L, "Wrong rate"))
                .isInstanceOf(AccessDeniedException.class);

        // Supervisor in same desk succeeds and voids both cashflows
        var cancelled = service.cancelDeal(SUPERVISOR_HCM, deal.getDealId(), IDEMPOTENCY_KEY, 0L, "Client requested cancellation");
        assertThat(cancelled.body().tradeStatus()).isEqualTo("CANCELLED");
        assertThat(cancelled.body().contractualCashflows())
                .allSatisfy(cf -> assertThat(cf.status()).isEqualTo("CANCELLED"));
    }

    private FxDealEntity sampleDraftDeal() {
        return new FxDealEntity(
                UUID.randomUUID(),
                "FXS-20261217-000001",
                DESK_HCM,
                "FX_HCM",
                BOOK_HCM,
                "HCM_SPOT_01",
                CPTY_VCB,
                "CPTY_VCB",
                "USD/VND",
                FxDirection.BUY,
                "USD",
                "VND",
                new BigDecimal("1000000.00"),
                new BigDecimal("25000.000000"),
                new BigDecimal("25000000000"),
                new BigDecimal("25400.000000"),
                TRADE_DATE,
                VALUE_DATE,
                null,
                TRADER_HCM.userId(),
                NOW
        );
    }

    @Test
    void approveDeal_setsUpdatedByToCheckerNotMaker_makerSwapFix() {
        FxDealEntity deal = samplePendingApprovalDeal();
        when(dealRepository.findById(deal.getDealId())).thenReturn(Optional.of(deal));
        when(legRepository.findByDealIdOrderByLegNumberAsc(deal.getDealId())).thenReturn(List.of());
        when(tradeEventRepository.findByDealIdOrderByOccurredAtUtcAsc(deal.getDealId())).thenReturn(List.of());
        when(cashflowRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        var approved = service.approveDeal(SUPERVISOR_HCM, deal.getDealId(),
                "22222222-2222-4333-8444-555555555555", 0L, "Rate verified");

        assertThat(approved.body().tradeStatus()).isEqualTo("BOOKED");
        assertThat(approved.body().approvalMode()).isEqualTo("MAKER_CHECKER");
        assertThat(approved.body().approvedBy()).isEqualTo(SUPERVISOR_HCM.userId());
        assertThat(approved.body().updatedBy()).isEqualTo(SUPERVISOR_HCM.userId());
        assertThat(approved.body().updatedBy()).isNotEqualTo(TRADER_HCM.userId());
        assertThat(approved.body().contractualCashflows()).hasSize(2);

        ArgumentCaptor<AuditEventRecord> auditCaptor = ArgumentCaptor.forClass(AuditEventRecord.class);
        verify(auditEventPublisher).publish(auditCaptor.capture());
        var auditRecord = auditCaptor.getValue();
        assertThat(auditRecord.action()).isEqualTo("DEAL_APPROVED");
        @SuppressWarnings("unchecked")
        var diff = (java.util.Map<String, Object>) auditRecord.redactedDiff();
        assertThat(diff.get("createdBy")).isEqualTo(TRADER_HCM.userId().toString());
        assertThat(diff.get("approvedBy")).isEqualTo(SUPERVISOR_HCM.userId().toString());
    }

    private FxDealEntity samplePendingApprovalDeal() {
        FxDealEntity deal = sampleDraftDeal();
        deal.markPendingApproval(com.enterprise.tfx.fxdeal.domain.LimitCheckStatus.SKIPPED_MVP, TRADER_HCM.userId(), NOW);
        return deal;
    }
}
