package com.enterprise.tfx.limit.api;

import com.enterprise.tfx.common.api.PageResponse;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.common.security.CurrentUserProvider;
import com.enterprise.tfx.limit.application.CounterpartyLimitCommandService;
import com.enterprise.tfx.limit.application.CounterpartyLimitQueryService;
import com.enterprise.tfx.limit.application.CounterpartyLimitResponse;
import com.enterprise.tfx.limit.application.LimitBreachEventResponse;
import com.enterprise.tfx.limit.application.LimitUtilizationResponse;
import com.enterprise.tfx.limit.domain.CounterpartyLimitEntity.LimitStatus;
import com.enterprise.tfx.limit.domain.LimitBreachEventEntity.BreachType;
import com.enterprise.tfx.limit.domain.LimitUtilizationEntity.UtilizationStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/limits")
@Validated
public class CounterpartyLimitController {

    private final CounterpartyLimitQueryService queryService;
    private final CounterpartyLimitCommandService commandService;
    private final CurrentUserProvider currentUserProvider;

    public CounterpartyLimitController(
            CounterpartyLimitQueryService queryService,
            CounterpartyLimitCommandService commandService,
            CurrentUserProvider currentUserProvider
    ) {
        this.queryService = queryService;
        this.commandService = commandService;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('LIMIT_READ')")
    public ResponseEntity<PageResponse<CounterpartyLimitResponse>> listLimits(
            @RequestParam(required = false) UUID counterpartyId,
            @RequestParam(required = false) LimitStatus status,
            @RequestParam(required = false) @Min(1) @Max(5) Integer tier,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return ResponseEntity.ok(queryService.listLimits(counterpartyId, status, tier, page, size));
    }

    @GetMapping("/{limitId}")
    @PreAuthorize("hasAuthority('LIMIT_READ')")
    public ResponseEntity<CounterpartyLimitResponse> getLimit(@PathVariable UUID limitId) {
        return ResponseEntity.ok(queryService.getLimit(limitId));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('LIMIT_UPDATE')")
    public ResponseEntity<CounterpartyLimitResponse> createLimit(
            @Valid @RequestBody CreateCounterpartyLimitRequest request
    ) {
        AuthenticatedUser actor = currentUserProvider.requireCurrentUser();
        CounterpartyLimitResponse created = commandService.createLimit(
                actor,
                request.counterpartyId(),
                request.tier(),
                request.limitCurrency(),
                request.limitAmountVnd(),
                request.warningThresholdPct(),
                request.status(),
                request.reason()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/{limitId}")
    @PreAuthorize("hasAuthority('LIMIT_UPDATE')")
    public ResponseEntity<CounterpartyLimitResponse> updateLimit(
            @PathVariable UUID limitId,
            @Valid @RequestBody UpdateCounterpartyLimitRequest request
    ) {
        AuthenticatedUser actor = currentUserProvider.requireCurrentUser();
        CounterpartyLimitResponse updated = commandService.updateLimit(
                actor,
                limitId,
                request.limitAmountVnd(),
                request.warningThresholdPct(),
                request.status(),
                request.expectedVersion(),
                request.reason()
        );
        return ResponseEntity.ok(updated);
    }

    @GetMapping("/utilizations")
    @PreAuthorize("hasAuthority('LIMIT_READ')")
    public ResponseEntity<PageResponse<LimitUtilizationResponse>> listUtilizations(
            @RequestParam(required = false) UUID counterpartyId,
            @RequestParam(required = false) UtilizationStatus status,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return ResponseEntity.ok(queryService.listUtilizations(counterpartyId, status, page, size));
    }

    @GetMapping("/breach-events")
    @PreAuthorize("hasAuthority('LIMIT_READ')")
    public ResponseEntity<PageResponse<LimitBreachEventResponse>> listBreachEvents(
            @RequestParam(required = false) UUID counterpartyId,
            @RequestParam(required = false) BreachType breachType,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return ResponseEntity.ok(queryService.listBreachEvents(counterpartyId, breachType, page, size));
    }
}
