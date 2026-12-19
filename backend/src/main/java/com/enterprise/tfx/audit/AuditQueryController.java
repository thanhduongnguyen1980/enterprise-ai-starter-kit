package com.enterprise.tfx.audit;

import com.enterprise.tfx.common.api.PageResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/audit-events")
public class AuditQueryController {

    private final AuditQueryService auditQueryService;

    public AuditQueryController(AuditQueryService auditQueryService) {
        this.auditQueryService = auditQueryService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('AUDIT_READ')")
    public ResponseEntity<PageResponse<AuditEventResponse>> listAuditEvents(
            @RequestParam(required = false) @Size(max = 64) String resourceType,
            @RequestParam(required = false) @Size(max = 128) String resourceId,
            @RequestParam(required = false) @Size(max = 128) String actorId,
            @RequestParam(required = false) @Size(max = 64) String traceId,
            @RequestParam(required = false) Instant fromUtc,
            @RequestParam(required = false) Instant toUtc,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return ResponseEntity.ok(auditQueryService.searchAuditEvents(
                resourceType,
                resourceId,
                actorId,
                traceId,
                fromUtc,
                toUtc,
                page,
                size
        ));
    }
}
