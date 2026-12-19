package com.enterprise.tfx.fxdeal.application;

import com.enterprise.tfx.audit.AuditEventPublisher;
import com.enterprise.tfx.audit.AuditEventRecord;
import com.enterprise.tfx.common.api.ForbiddenScopeException;
import com.enterprise.tfx.common.api.PageResponse;
import com.enterprise.tfx.common.api.ResourceNotFoundException;
import com.enterprise.tfx.common.observability.TraceCorrelationFilter;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.common.security.DeskScopeGuard;
import com.enterprise.tfx.fxdeal.domain.ContractualCashflowEntity;
import com.enterprise.tfx.fxdeal.domain.FxDealEntity;
import com.enterprise.tfx.fxdeal.domain.FxDealLegEntity;
import com.enterprise.tfx.fxdeal.domain.TradeEventEntity;
import com.enterprise.tfx.fxdeal.domain.TradeLifecycleStatus;
import com.enterprise.tfx.fxdeal.infrastructure.ContractualCashflowRepository;
import com.enterprise.tfx.fxdeal.infrastructure.FxDealLegRepository;
import com.enterprise.tfx.fxdeal.infrastructure.FxDealRepository;
import com.enterprise.tfx.fxdeal.infrastructure.FxDealSearchRepository;
import com.enterprise.tfx.fxdeal.infrastructure.TradeEventRepository;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only blotter and deal inspection service enforcing Desk Anti-IDOR (BR-IDOR-01, ADR-0008).
 */
@Service
@Transactional(readOnly = true)
public class FxDealQueryService {

    private static final String GLOBAL_READ_AUTHORITY = "FX_DEAL_GLOBAL_READ";

    private final FxDealRepository dealRepository;
    private final FxDealSearchRepository searchRepository;
    private final FxDealLegRepository legRepository;
    private final ContractualCashflowRepository cashflowRepository;
    private final TradeEventRepository tradeEventRepository;
    private final DeskScopeGuard deskScopeGuard;
    private final AuditEventPublisher auditEventPublisher;
    private final Clock clock;

    public FxDealQueryService(
            FxDealRepository dealRepository,
            FxDealSearchRepository searchRepository,
            FxDealLegRepository legRepository,
            ContractualCashflowRepository cashflowRepository,
            TradeEventRepository tradeEventRepository,
            DeskScopeGuard deskScopeGuard,
            AuditEventPublisher auditEventPublisher,
            Clock clock
    ) {
        this.dealRepository = dealRepository;
        this.searchRepository = searchRepository;
        this.legRepository = legRepository;
        this.cashflowRepository = cashflowRepository;
        this.tradeEventRepository = tradeEventRepository;
        this.deskScopeGuard = deskScopeGuard;
        this.auditEventPublisher = auditEventPublisher;
        this.clock = clock;
    }

    public PageResponse<FxDealSummaryResponse> searchDeals(
            AuthenticatedUser currentUser,
            FxDealSearchCriteria criteria,
            int page,
            int size
    ) {
        Optional<Set<UUID>> deskFilter = deskScopeGuard.resolveReadDeskFilter(currentUser, GLOBAL_READ_AUTHORITY);
        Set<UUID> allowedDesks = null;
        if (deskFilter.isPresent()) {
            allowedDesks = deskFilter.get();
            if (allowedDesks.isEmpty()) {
                return new PageResponse<>(List.of(), page, size, 0L, 0);
            }
        }

        Page<FxDealSummaryResponse> result = searchRepository.search(
                allowedDesks,
                criteria.status(),
                criteria.currencyPair(),
                criteria.counterpartyId(),
                criteria.bookId(),
                criteria.tradeDateFrom(),
                criteria.tradeDateTo(),
                PageRequest.of(page, size)
        ).map(FxDealSummaryResponse::from);

        return PageResponse.from(result);
    }

    /**
     * Returns actionable 4-eyes pending approvals strictly within the caller's assigned desks
     * (never bypassed by global read authorities), excluding deals created or last modified by caller.
     */
    public PendingApprovalSummaryResponse getPendingApprovals(AuthenticatedUser currentUser, int limit) {
        if (currentUser == null || currentUser.deskIds().isEmpty()) {
            return new PendingApprovalSummaryResponse(0L, List.of());
        }
        Set<UUID> deskIds = currentUser.deskIds();
        UUID actorId = currentUser.userId();
        long pendingCount = dealRepository.countEligiblePendingApprovals(
                TradeLifecycleStatus.PENDING_APPROVAL,
                deskIds,
                actorId
        );
        if (pendingCount == 0L) {
            return new PendingApprovalSummaryResponse(0L, List.of());
        }
        List<FxDealSummaryResponse> items = dealRepository.findEligiblePendingApprovals(
                TradeLifecycleStatus.PENDING_APPROVAL,
                deskIds,
                actorId,
                PageRequest.of(0, limit)
        ).stream().map(FxDealSummaryResponse::from).toList();
        return new PendingApprovalSummaryResponse(pendingCount, items);
    }

    public FxDealDetailResponse getDeal(AuthenticatedUser currentUser, UUID dealId) {
        FxDealEntity deal = dealRepository.findById(dealId)
                .orElseThrow(() -> new ResourceNotFoundException("FX Spot deal not found: " + dealId));

        try {
            deskScopeGuard.requireDeskReadAccess(currentUser, deal.getDeskId(), GLOBAL_READ_AUTHORITY);
        } catch (ForbiddenScopeException ex) {
            auditEventPublisher.publishIndependent(new AuditEventRecord(
                    UUID.randomUUID(),
                    clock.instant(),
                    currentUser.userId().toString(),
                    currentUser.roles().stream().sorted().findFirst().orElse("UNKNOWN"),
                    "FX_DEAL_READ_DENIED_DESK_SCOPE",
                    "FX_DEAL",
                    dealId.toString(),
                    AuditEventRecord.AuditOutcome.DENIED,
                    TraceCorrelationFilter.resolveCurrentTraceId(null),
                    Map.of("dealDeskCode", deal.getDeskCode(), "reason", "Cross-desk read attempt blocked")
            ));
            throw ex;
        }

        List<FxDealLegEntity> legs = legRepository.findByDealIdOrderByLegNumberAsc(dealId);
        List<ContractualCashflowEntity> cashflows =
                cashflowRepository.findByDealIdOrderByDirectionDescCurrencyAsc(dealId);
        List<TradeEventEntity> events = tradeEventRepository.findByDealIdOrderByOccurredAtUtcAsc(dealId);

        return FxDealDetailResponse.from(deal, legs, cashflows, events);
    }
}
