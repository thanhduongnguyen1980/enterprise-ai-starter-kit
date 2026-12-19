package com.enterprise.tfx.limit.application;

import com.enterprise.tfx.audit.AuditEventPublisher;
import com.enterprise.tfx.audit.AuditEventRecord;
import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;
import com.enterprise.tfx.common.api.FieldValidationError;
import com.enterprise.tfx.common.api.ResourceNotFoundException;
import com.enterprise.tfx.common.observability.TraceCorrelationFilter;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.limit.domain.CounterpartyLimitEntity;
import com.enterprise.tfx.limit.domain.CounterpartyLimitEntity.LimitStatus;
import com.enterprise.tfx.limit.infrastructure.CounterpartyLimitRepository;
import com.enterprise.tfx.limit.infrastructure.ReferenceDataAdapter;
import com.enterprise.tfx.referencedata.application.CounterpartySpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Write-side use cases for counterparty credit limit configuration (Wave 2B / ADR-0004).
 * Enforces active counterparty/currency validation, uniqueness on (counterpartyId, tier),
 * optimistic locking on updates, and immutable audit logging via {@link AuditEventPublisher}.
 */
@Service
public class CounterpartyLimitCommandService {

    private static final BigDecimal MAX_AMOUNT_19_4 = new BigDecimal("999999999999999.9999");
    private static final BigDecimal MIN_WARNING_PCT = new BigDecimal("50.00");
    private static final BigDecimal MAX_WARNING_PCT = new BigDecimal("99.00");

    private final CounterpartyLimitRepository limitRepository;
    private final CounterpartyLimitQueryService queryService;
    private final ReferenceDataAdapter referenceDataAdapter;
    private final AuditEventPublisher auditEventPublisher;
    private final Clock clock;

    public CounterpartyLimitCommandService(
            CounterpartyLimitRepository limitRepository,
            CounterpartyLimitQueryService queryService,
            ReferenceDataAdapter referenceDataAdapter,
            AuditEventPublisher auditEventPublisher,
            Clock clock
    ) {
        this.limitRepository = limitRepository;
        this.queryService = queryService;
        this.referenceDataAdapter = referenceDataAdapter;
        this.auditEventPublisher = auditEventPublisher;
        this.clock = clock;
    }

    @Transactional
    public CounterpartyLimitResponse createLimit(
            AuthenticatedUser actor,
            UUID counterpartyId,
            int tier,
            String limitCurrency,
            BigDecimal limitAmountVnd,
            BigDecimal warningThresholdPct,
            LimitStatus status,
            String reason
    ) {
        if (tier < 1 || tier > 5) {
            throw new DomainException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    CommonErrorCode.BUSINESS_RULE_VIOLATION,
                    "Limit tier must be between 1 and 5.",
                    List.of(new FieldValidationError("tier", "must be between 1 and 5"))
            );
        }
        String normalizedCurrency = normalizeVndCurrency(limitCurrency);
        BigDecimal normalizedAmount = normalizePositiveAmount(limitAmountVnd);
        BigDecimal normalizedWarningPct = normalizeWarningThreshold(warningThresholdPct);
        String trimmedReason = normalizeReason(reason);

        CounterpartySpec counterparty = referenceDataAdapter.getActiveCounterpartySpec(counterpartyId);
        if (!referenceDataAdapter.isCurrencyActive(normalizedCurrency)) {
            throw new DomainException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    CommonErrorCode.BUSINESS_RULE_VIOLATION,
                    "Limit currency is not active: " + normalizedCurrency,
                    List.of(new FieldValidationError("limitCurrency", "must reference an active currency"))
            );
        }

        if (limitRepository.existsByCounterpartyIdAndTier(counterpartyId, tier)) {
            throw new DomainException(
                    DomainErrorCategory.CONFLICT,
                    CommonErrorCode.CONCURRENT_MODIFICATION,
                    "A credit limit for this counterparty and tier already exists."
            );
        }

        Instant now = Instant.now(clock);
        LimitStatus effectiveStatus = status == null ? LimitStatus.ACTIVE : status;
        CounterpartyLimitEntity entity = new CounterpartyLimitEntity(
                UUID.randomUUID(),
                counterpartyId,
                tier,
                normalizedCurrency,
                normalizedAmount,
                normalizedWarningPct,
                effectiveStatus,
                now
        );
        CounterpartyLimitEntity saved = limitRepository.saveAndFlush(entity);

        Map<String, Object> auditDiff = new LinkedHashMap<>();
        auditDiff.put("counterpartyId", counterparty.counterpartyId().toString());
        auditDiff.put("counterpartyCode", counterparty.code());
        auditDiff.put("reason", trimmedReason);
        auditDiff.put("after", snapshot(saved));

        publishAudit(actor, now, "LIMIT_CREATED", saved.getLimitId(), auditDiff);
        return queryService.toLimitResponse(saved);
    }

    @Transactional
    public CounterpartyLimitResponse updateLimit(
            AuthenticatedUser actor,
            UUID limitId,
            BigDecimal limitAmountVnd,
            BigDecimal warningThresholdPct,
            LimitStatus status,
            long expectedVersion,
            String reason
    ) {
        CounterpartyLimitEntity entity = limitRepository.findById(limitId)
                .orElseThrow(() -> new ResourceNotFoundException("Counterparty limit not found: " + limitId));

        long currentVersion = entity.getVersion() == null ? 0L : entity.getVersion();
        if (!Objects.equals(currentVersion, expectedVersion)) {
            throw new DomainException(
                    DomainErrorCategory.CONFLICT,
                    CommonErrorCode.CONCURRENT_MODIFICATION,
                    "Counterparty limit was modified by another request. Reload and retry."
            );
        }

        BigDecimal normalizedAmount = normalizePositiveAmount(limitAmountVnd);
        BigDecimal normalizedWarningPct = normalizeWarningThreshold(warningThresholdPct);
        LimitStatus effectiveStatus = Objects.requireNonNull(status, "status is required");
        String trimmedReason = normalizeReason(reason);

        Map<String, Object> before = snapshot(entity);
        Instant now = Instant.now(clock);
        entity.update(
                entity.getTier(),
                entity.getLimitCurrency(),
                normalizedAmount,
                normalizedWarningPct,
                effectiveStatus,
                now
        );
        CounterpartyLimitEntity saved = limitRepository.saveAndFlush(entity);

        Map<String, Object> auditDiff = new LinkedHashMap<>();
        auditDiff.put("counterpartyId", saved.getCounterpartyId().toString());
        auditDiff.put("reason", trimmedReason);
        auditDiff.put("before", before);
        auditDiff.put("after", snapshot(saved));

        publishAudit(actor, now, "LIMIT_UPDATED", saved.getLimitId(), auditDiff);
        return queryService.toLimitResponse(saved);
    }

    private void publishAudit(
            AuthenticatedUser actor,
            Instant now,
            String action,
            UUID limitId,
            Map<String, Object> auditDiff
    ) {
        String traceId = TraceCorrelationFilter.resolveCurrentTraceId(null);
        String actorRole = actor.roles().stream().sorted().findFirst().orElse("UNKNOWN");
        auditEventPublisher.publish(new AuditEventRecord(
                UUID.randomUUID(),
                now,
                actor.userId().toString(),
                actorRole,
                action,
                "COUNTERPARTY_LIMIT",
                limitId.toString(),
                AuditEventRecord.AuditOutcome.SUCCESS,
                traceId,
                auditDiff
        ));
    }

    private static String normalizeVndCurrency(String currencyCode) {
        String normalized = currencyCode == null ? "" : currencyCode.trim().toUpperCase(Locale.ROOT);
        if (!"VND".equals(normalized)) {
            throw new DomainException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    CommonErrorCode.BUSINESS_RULE_VIOLATION,
                    "Counterparty limits must be denominated in VND.",
                    List.of(new FieldValidationError("limitCurrency", "must be VND"))
            );
        }
        return normalized;
    }

    private static BigDecimal normalizePositiveAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0 || amount.compareTo(MAX_AMOUNT_19_4) > 0) {
            throw new DomainException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    CommonErrorCode.BUSINESS_RULE_VIOLATION,
                    "limitAmountVnd must be positive and within NUMERIC(19,4) range.",
                    List.of(new FieldValidationError("limitAmountVnd", "must be > 0 and <= 999999999999999.9999"))
            );
        }
        return amount.setScale(4, RoundingMode.HALF_UP);
    }

    private static BigDecimal normalizeWarningThreshold(BigDecimal pct) {
        if (pct == null || pct.compareTo(MIN_WARNING_PCT) < 0 || pct.compareTo(MAX_WARNING_PCT) > 0) {
            throw new DomainException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    CommonErrorCode.BUSINESS_RULE_VIOLATION,
                    "warningThresholdPct must be between 50.00 and 99.00.",
                    List.of(new FieldValidationError("warningThresholdPct", "must be between 50.00 and 99.00"))
            );
        }
        return pct.setScale(2, RoundingMode.HALF_UP);
    }

    private static String normalizeReason(String reason) {
        String trimmed = reason == null ? "" : reason.trim();
        if (trimmed.length() < 3 || trimmed.length() > 500) {
            throw new DomainException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    CommonErrorCode.BUSINESS_RULE_VIOLATION,
                    "reason must be between 3 and 500 characters.",
                    List.of(new FieldValidationError("reason", "must be between 3 and 500 characters"))
            );
        }
        return trimmed;
    }

    private static Map<String, Object> snapshot(CounterpartyLimitEntity entity) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("tier", entity.getTier());
        snapshot.put("limitCurrency", entity.getLimitCurrency());
        snapshot.put("limitAmountVnd", entity.getLimitAmountVnd().toPlainString());
        snapshot.put("warningThresholdPct", entity.getWarningThresholdPct().toPlainString());
        snapshot.put("status", entity.getStatus().name());
        snapshot.put("version", entity.getVersion() == null ? 0L : entity.getVersion());
        return snapshot;
    }
}
