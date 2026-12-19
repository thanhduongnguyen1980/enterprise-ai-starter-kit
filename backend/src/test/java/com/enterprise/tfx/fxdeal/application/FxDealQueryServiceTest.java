package com.enterprise.tfx.fxdeal.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.enterprise.tfx.audit.AuditEventPublisher;
import com.enterprise.tfx.audit.AuditEventRecord;
import com.enterprise.tfx.common.api.ForbiddenScopeException;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.common.security.DeskScopeGuard;
import com.enterprise.tfx.fxdeal.domain.FxDealEntity;
import com.enterprise.tfx.fxdeal.domain.FxDirection;
import com.enterprise.tfx.fxdeal.domain.TradeLifecycleStatus;
import com.enterprise.tfx.fxdeal.infrastructure.ContractualCashflowRepository;
import com.enterprise.tfx.fxdeal.infrastructure.FxDealLegRepository;
import com.enterprise.tfx.fxdeal.infrastructure.FxDealRepository;
import com.enterprise.tfx.fxdeal.infrastructure.FxDealSearchRepository;
import com.enterprise.tfx.fxdeal.infrastructure.TradeEventRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

class FxDealQueryServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-17T03:00:00Z");
    private static final UUID DESK_HCM = UUID.fromString("20000000-0000-4000-8000-000000000001");
    private static final UUID DESK_HN = UUID.fromString("20000000-0000-4000-8000-000000000002");

    private FxDealRepository dealRepository;
    private FxDealSearchRepository searchRepository;
    private FxDealLegRepository legRepository;
    private ContractualCashflowRepository cashflowRepository;
    private TradeEventRepository tradeEventRepository;
    private AuditEventPublisher auditEventPublisher;
    private FxDealQueryService service;

    @BeforeEach
    void setUp() {
        dealRepository = mock(FxDealRepository.class);
        searchRepository = mock(FxDealSearchRepository.class);
        legRepository = mock(FxDealLegRepository.class);
        cashflowRepository = mock(ContractualCashflowRepository.class);
        tradeEventRepository = mock(TradeEventRepository.class);
        auditEventPublisher = mock(AuditEventPublisher.class);
        service = new FxDealQueryService(
                dealRepository,
                searchRepository,
                legRepository,
                cashflowRepository,
                tradeEventRepository,
                new DeskScopeGuard(),
                auditEventPublisher,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void restrictsBlotterAndDetailByDeskForFrontOfficeAndAllowsCrossDeskForGlobalRead() {
        UUID dealId = UUID.randomUUID();
        FxDealEntity hcmDeal = new FxDealEntity(
                dealId, "FXS-20261217-000010", DESK_HCM, "FX_HCM", UUID.randomUUID(), "HCM_SPOT_01",
                UUID.randomUUID(), "CPTY_VCB", "USD/VND", FxDirection.BUY, "USD", "VND",
                new BigDecimal("500000.00"), new BigDecimal("25000.000000"), new BigDecimal("12500000000"),
                new BigDecimal("25400.000000"), LocalDate.of(2026, 12, 17), LocalDate.of(2026, 12, 21),
                null, UUID.randomUUID(), NOW
        );
        when(dealRepository.findById(dealId)).thenReturn(Optional.of(hcmDeal));
        when(legRepository.findByDealIdOrderByLegNumberAsc(dealId)).thenReturn(List.of());
        when(cashflowRepository.findByDealIdOrderByDirectionDescCurrencyAsc(dealId)).thenReturn(List.of());
        when(tradeEventRepository.findByDealIdOrderByOccurredAtUtcAsc(dealId)).thenReturn(List.of());

        AuthenticatedUser traderHn = new AuthenticatedUser(
                UUID.randomUUID(), "trader_hn01", Set.of("FO_TRADER"), Set.of("FX_DEAL_READ"), Set.of(DESK_HN)
        );
        AuthenticatedUser riskOfficer = new AuthenticatedUser(
                UUID.randomUUID(), "risk_mo01", Set.of("MO_RISK"), Set.of("FX_DEAL_GLOBAL_READ"), Set.of()
        );

        // Cross-desk detail read blocked + DENIED audit published via REQUIRES_NEW
        assertThatThrownBy(() -> service.getDeal(traderHn, dealId))
                .isInstanceOf(ForbiddenScopeException.class);
        verify(auditEventPublisher).publishIndependent(any(AuditEventRecord.class));

        // Oversight role with FX_DEAL_GLOBAL_READ succeeds across desks
        FxDealDetailResponse detail = service.getDeal(riskOfficer, dealId);
        assertThat(detail.dealRef()).isEqualTo("FXS-20261217-000010");

        // Blotter search passes desk filter for FO and null (global) for MO_RISK
        FxDealSearchCriteria emptyCriteria = new FxDealSearchCriteria(null, null, null, null, null, null);
        when(searchRepository.search(eq(Set.of(DESK_HN)), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of()));
        when(searchRepository.search(isNull(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(hcmDeal)));

        assertThat(service.searchDeals(traderHn, emptyCriteria, 0, 20).items()).isEmpty();
        assertThat(service.searchDeals(riskOfficer, emptyCriteria, 0, 20).items()).hasSize(1);
    }

    @Test
    void returnsActionablePendingApprovalsScopedToCallerDesksExcludingSelf() {
        AuthenticatedUser noDeskChecker = new AuthenticatedUser(
                UUID.randomUUID(), "checker_empty", Set.of("CUSTOM_CHECKER"),
                Set.of("FX_DEAL_APPROVE", "FX_DEAL_GLOBAL_READ"), Set.of()
        );
        PendingApprovalSummaryResponse empty = service.getPendingApprovals(noDeskChecker, 5);
        assertThat(empty.pendingCount()).isZero();
        assertThat(empty.items()).isEmpty();
        verifyNoInteractions(dealRepository);

        UUID checkerId = UUID.randomUUID();
        UUID makerId = UUID.randomUUID();
        AuthenticatedUser checker = new AuthenticatedUser(
                checkerId, "sup_hcm01", Set.of("FO_SUPERVISOR"),
                Set.of("FX_DEAL_READ", "FX_DEAL_APPROVE", "FX_DEAL_GLOBAL_READ"), Set.of(DESK_HCM)
        );
        FxDealEntity pendingDeal = new FxDealEntity(
                UUID.randomUUID(), "FXS-20261220-000042", DESK_HCM, "FX_HCM", UUID.randomUUID(), "HCM_SPOT_01",
                UUID.randomUUID(), "CPTY_VCB", "USD/VND", FxDirection.BUY, "USD", "VND",
                new BigDecimal("250000.00"), new BigDecimal("25400.000000"), new BigDecimal("6350000000"),
                new BigDecimal("25400.000000"), LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 22),
                null, makerId, NOW
        );
        when(dealRepository.countEligiblePendingApprovals(
                TradeLifecycleStatus.PENDING_APPROVAL, Set.of(DESK_HCM), checkerId
        )).thenReturn(3L);
        when(dealRepository.findEligiblePendingApprovals(
                TradeLifecycleStatus.PENDING_APPROVAL, Set.of(DESK_HCM), checkerId, PageRequest.of(0, 5)
        )).thenReturn(List.of(pendingDeal));

        PendingApprovalSummaryResponse result = service.getPendingApprovals(checker, 5);
        assertThat(result.pendingCount()).isEqualTo(3L);
        assertThat(result.items()).hasSize(1);
        assertThat(result.items().get(0).dealRef()).isEqualTo("FXS-20261220-000042");
        assertThat(result.items().get(0).createdBy()).isEqualTo(makerId);
        verify(dealRepository).countEligiblePendingApprovals(
                TradeLifecycleStatus.PENDING_APPROVAL, Set.of(DESK_HCM), checkerId
        );
        verify(dealRepository).findEligiblePendingApprovals(
                TradeLifecycleStatus.PENDING_APPROVAL, Set.of(DESK_HCM), checkerId, PageRequest.of(0, 5)
        );
    }
}
