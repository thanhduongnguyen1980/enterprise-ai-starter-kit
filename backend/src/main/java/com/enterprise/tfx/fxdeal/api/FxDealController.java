package com.enterprise.tfx.fxdeal.api;

import com.enterprise.tfx.common.api.PageResponse;
import com.enterprise.tfx.common.idempotency.IdempotencyExecutionResult;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.common.security.CurrentUserProvider;
import com.enterprise.tfx.fxdeal.application.CreateFxDealCommand;
import com.enterprise.tfx.fxdeal.application.FxDealCommandService;
import com.enterprise.tfx.fxdeal.application.FxDealDetailResponse;
import com.enterprise.tfx.fxdeal.application.FxDealQueryService;
import com.enterprise.tfx.fxdeal.application.FxDealSearchCriteria;
import com.enterprise.tfx.fxdeal.application.FxDealSummaryResponse;
import com.enterprise.tfx.fxdeal.application.PendingApprovalSummaryResponse;
import com.enterprise.tfx.fxdeal.application.UpdateFxDealCommand;
import com.enterprise.tfx.fxdeal.domain.TradeLifecycleStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.net.URI;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/fx-deals")
@Validated
public class FxDealController {

    public static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";
    public static final String IDEMPOTENCY_REPLAYED_HEADER = "Idempotency-Replayed";

    private final FxDealCommandService commandService;
    private final FxDealQueryService queryService;
    private final CurrentUserProvider currentUserProvider;

    public FxDealController(
            FxDealCommandService commandService,
            FxDealQueryService queryService,
            CurrentUserProvider currentUserProvider
    ) {
        this.commandService = commandService;
        this.queryService = queryService;
        this.currentUserProvider = currentUserProvider;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('FX_DEAL_CREATE')")
    public ResponseEntity<FxDealDetailResponse> createFxDeal(
            @RequestHeader(IDEMPOTENCY_KEY_HEADER) String idempotencyKey,
            @Valid @RequestBody CreateFxDealRequest request
    ) {
        AuthenticatedUser actor = currentUserProvider.requireCurrentUser();
        CreateFxDealCommand command = new CreateFxDealCommand(
                request.bookId(),
                request.counterpartyId(),
                request.currencyPair(),
                request.direction(),
                request.baseAmount(),
                request.dealRate(),
                request.valueDate(),
                request.remarks()
        );
        IdempotencyExecutionResult<FxDealDetailResponse> result =
                commandService.createDeal(actor, idempotencyKey, command);
        return toIdempotentResponse(result);
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('FX_DEAL_READ', 'FX_DEAL_GLOBAL_READ')")
    public ResponseEntity<PageResponse<FxDealSummaryResponse>> listFxDeals(
            @RequestParam(required = false) TradeLifecycleStatus status,
            @RequestParam(required = false)
            @Pattern(regexp = "^[A-Z]{3}/[A-Z]{3}$", message = "currencyPair must match BASE/QUOTE")
            String currencyPair,
            @RequestParam(required = false) UUID counterpartyId,
            @RequestParam(required = false) UUID bookId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tradeDateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tradeDateTo,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        AuthenticatedUser actor = currentUserProvider.requireCurrentUser();
        FxDealSearchCriteria criteria = new FxDealSearchCriteria(
                status, currencyPair, counterpartyId, bookId, tradeDateFrom, tradeDateTo
        );
        return ResponseEntity.ok(queryService.searchDeals(actor, criteria, page, size));
    }

    @GetMapping("/pending-approvals")
    @PreAuthorize("hasAuthority('FX_DEAL_APPROVE')")
    public ResponseEntity<PendingApprovalSummaryResponse> getPendingApprovals(
            @RequestParam(defaultValue = "5") @Min(1) @Max(20) int limit
    ) {
        AuthenticatedUser actor = currentUserProvider.requireCurrentUser();
        return ResponseEntity.ok(queryService.getPendingApprovals(actor, limit));
    }

    @GetMapping("/{dealId}")
    @PreAuthorize("hasAnyAuthority('FX_DEAL_READ', 'FX_DEAL_GLOBAL_READ')")
    public ResponseEntity<FxDealDetailResponse> getFxDeal(@PathVariable UUID dealId) {
        AuthenticatedUser actor = currentUserProvider.requireCurrentUser();
        return ResponseEntity.ok(queryService.getDeal(actor, dealId));
    }

    @PutMapping("/{dealId}")
    @PreAuthorize("hasAuthority('FX_DEAL_UPDATE')")
    public ResponseEntity<FxDealDetailResponse> updateFxDeal(
            @PathVariable UUID dealId,
            @Valid @RequestBody UpdateFxDealRequest request
    ) {
        AuthenticatedUser actor = currentUserProvider.requireCurrentUser();
        UpdateFxDealCommand command = new UpdateFxDealCommand(
                request.bookId(),
                request.counterpartyId(),
                request.currencyPair(),
                request.direction(),
                request.baseAmount(),
                request.dealRate(),
                request.valueDate(),
                request.remarks(),
                request.expectedVersion()
        );
        return ResponseEntity.ok(commandService.updateDeal(actor, dealId, command));
    }

    @PostMapping("/{dealId}/submit")
    @PreAuthorize("hasAuthority('FX_DEAL_SUBMIT')")
    public ResponseEntity<FxDealDetailResponse> submitFxDeal(
            @PathVariable UUID dealId,
            @RequestHeader(IDEMPOTENCY_KEY_HEADER) String idempotencyKey,
            @Valid @RequestBody DealActionRequest request
    ) {
        AuthenticatedUser actor = currentUserProvider.requireCurrentUser();
        IdempotencyExecutionResult<FxDealDetailResponse> result = commandService.submitDeal(
                actor, dealId, idempotencyKey, request.expectedVersion(), request.reason()
        );
        return toIdempotentResponse(result);
    }

    @PostMapping("/{dealId}/approve")
    @PreAuthorize("hasAuthority('FX_DEAL_APPROVE')")
    public ResponseEntity<FxDealDetailResponse> approveFxDeal(
            @PathVariable UUID dealId,
            @RequestHeader(IDEMPOTENCY_KEY_HEADER) String idempotencyKey,
            @Valid @RequestBody DealActionRequest request
    ) {
        AuthenticatedUser actor = currentUserProvider.requireCurrentUser();
        IdempotencyExecutionResult<FxDealDetailResponse> result = commandService.approveDeal(
                actor, dealId, idempotencyKey, request.expectedVersion(), request.reason()
        );
        return toIdempotentResponse(result);
    }

    @PostMapping("/{dealId}/reject")
    @PreAuthorize("hasAuthority('FX_DEAL_APPROVE')")
    public ResponseEntity<FxDealDetailResponse> rejectFxDeal(
            @PathVariable UUID dealId,
            @RequestHeader(IDEMPOTENCY_KEY_HEADER) String idempotencyKey,
            @Valid @RequestBody DealReasonActionRequest request
    ) {
        AuthenticatedUser actor = currentUserProvider.requireCurrentUser();
        IdempotencyExecutionResult<FxDealDetailResponse> result = commandService.rejectDeal(
                actor, dealId, idempotencyKey, request.expectedVersion(), request.reason()
        );
        return toIdempotentResponse(result);
    }

    @PostMapping("/{dealId}/cancel")
    @PreAuthorize("hasAnyAuthority('FX_DEAL_CANCEL', 'FX_DEAL_CANCEL_BOOKED')")
    public ResponseEntity<FxDealDetailResponse> cancelFxDeal(
            @PathVariable UUID dealId,
            @RequestHeader(IDEMPOTENCY_KEY_HEADER) String idempotencyKey,
            @Valid @RequestBody DealReasonActionRequest request
    ) {
        AuthenticatedUser actor = currentUserProvider.requireCurrentUser();
        IdempotencyExecutionResult<FxDealDetailResponse> result = commandService.cancelDeal(
                actor, dealId, idempotencyKey, request.expectedVersion(), request.reason()
        );
        return toIdempotentResponse(result);
    }

    private static ResponseEntity<FxDealDetailResponse> toIdempotentResponse(
            IdempotencyExecutionResult<FxDealDetailResponse> result
    ) {
        ResponseEntity.BodyBuilder builder = ResponseEntity.status(result.statusCode());
        if (result.locationHeader() != null && !result.locationHeader().isBlank()) {
            builder.location(URI.create(result.locationHeader()));
        }
        if (result.replayed()) {
            builder.header(IDEMPOTENCY_REPLAYED_HEADER, "true");
        }
        return builder.body(result.body());
    }
}
