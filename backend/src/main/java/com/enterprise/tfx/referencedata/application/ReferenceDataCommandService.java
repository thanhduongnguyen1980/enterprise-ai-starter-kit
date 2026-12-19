package com.enterprise.tfx.referencedata.application;

import com.enterprise.tfx.audit.AuditEventPublisher;
import com.enterprise.tfx.audit.AuditEventRecord;
import com.enterprise.tfx.common.api.CommonErrorCode;
import com.enterprise.tfx.common.api.DomainErrorCategory;
import com.enterprise.tfx.common.api.DomainException;
import com.enterprise.tfx.common.api.ResourceNotFoundException;
import com.enterprise.tfx.common.observability.TraceCorrelationFilter;
import com.enterprise.tfx.common.outbox.OutboxEventPayload;
import com.enterprise.tfx.common.outbox.OutboxEventWriter;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.enterprise.tfx.referencedata.domain.CounterpartyEntity;
import com.enterprise.tfx.referencedata.domain.CurrencyEntity;
import com.enterprise.tfx.referencedata.domain.CurrencyPairEntity;
import com.enterprise.tfx.referencedata.domain.HolidayCalendarEntity;
import com.enterprise.tfx.referencedata.domain.ReferenceDataStatus;
import com.enterprise.tfx.referencedata.infrastructure.CounterpartyRepository;
import com.enterprise.tfx.referencedata.infrastructure.CurrencyPairRepository;
import com.enterprise.tfx.referencedata.infrastructure.CurrencyRepository;
import com.enterprise.tfx.referencedata.infrastructure.HolidayCalendarRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Governs Reference Data mutations (currencies, currency pairs, counterparties, holiday calendars).
 * Enforces REF_DATA_CREATE / REF_DATA_UPDATE invariants, optimistic locking, immutable audit logging,
 * and transactional outbox event emission.
 */
@Service
public class ReferenceDataCommandService {

    private static final Set<String> VALID_PARTY_TYPES = Set.of(
            "BANK", "INTERBANK", "CORPORATE", "FI", "CENTRAL_BANK"
    );

    private final CurrencyRepository currencyRepository;
    private final CurrencyPairRepository currencyPairRepository;
    private final CounterpartyRepository counterpartyRepository;
    private final HolidayCalendarRepository holidayCalendarRepository;
    private final AuditEventPublisher auditEventPublisher;
    private final OutboxEventWriter outboxEventWriter;
    private final Clock clock;

    public ReferenceDataCommandService(
            CurrencyRepository currencyRepository,
            CurrencyPairRepository currencyPairRepository,
            CounterpartyRepository counterpartyRepository,
            HolidayCalendarRepository holidayCalendarRepository,
            AuditEventPublisher auditEventPublisher,
            OutboxEventWriter outboxEventWriter,
            Clock clock
    ) {
        this.currencyRepository = currencyRepository;
        this.currencyPairRepository = currencyPairRepository;
        this.counterpartyRepository = counterpartyRepository;
        this.holidayCalendarRepository = holidayCalendarRepository;
        this.auditEventPublisher = auditEventPublisher;
        this.outboxEventWriter = outboxEventWriter;
        this.clock = clock;
    }

    @Transactional
    public CurrencyResponse createCurrency(
            AuthenticatedUser actor,
            String code,
            String name,
            int decimalScale,
            String defaultCalendarCode,
            String status
    ) {
        String normalizedCode = code.trim().toUpperCase(Locale.ROOT);
        if (currencyRepository.existsByCodeIgnoreCase(normalizedCode)) {
            throw conflict("Currency already exists: " + normalizedCode);
        }
        Instant now = clock.instant();
        CurrencyEntity entity = new CurrencyEntity(
                normalizedCode,
                name.trim(),
                decimalScale,
                defaultCalendarCode.trim().toUpperCase(Locale.ROOT),
                parseStatus(status),
                now
        );
        CurrencyEntity saved = currencyRepository.saveAndFlush(entity);
        CurrencyResponse response = CurrencyResponse.from(saved);

        Map<String, Object> snapshot = snapshotCurrency(saved);
        publishMutationEvents(
                actor,
                now,
                "REF_DATA_CREATED",
                "REF_DATA_CURRENCY",
                saved.getCode(),
                UUID.nameUUIDFromBytes(("CURRENCY:" + saved.getCode()).getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                "ReferenceDataCurrencyCreated",
                null,
                snapshot
        );
        return response;
    }

    @Transactional
    public CurrencyResponse updateCurrency(
            AuthenticatedUser actor,
            String code,
            String name,
            int decimalScale,
            String defaultCalendarCode,
            String status,
            long expectedVersion
    ) {
        String normalizedCode = code.trim().toUpperCase(Locale.ROOT);
        CurrencyEntity entity = currencyRepository.findById(normalizedCode)
                .orElseThrow(() -> new ResourceNotFoundException("Currency not found: " + normalizedCode));
        assertVersionMatch(entity.getVersion(), expectedVersion, "Currency");

        Map<String, Object> before = snapshotCurrency(entity);
        Instant now = clock.instant();
        entity.update(
                name.trim(),
                decimalScale,
                defaultCalendarCode.trim().toUpperCase(Locale.ROOT),
                parseStatus(status),
                now
        );
        CurrencyEntity saved = currencyRepository.saveAndFlush(entity);
        CurrencyResponse response = CurrencyResponse.from(saved);

        publishMutationEvents(
                actor,
                now,
                "REF_DATA_UPDATED",
                "REF_DATA_CURRENCY",
                saved.getCode(),
                UUID.nameUUIDFromBytes(("CURRENCY:" + saved.getCode()).getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                "ReferenceDataCurrencyUpdated",
                before,
                snapshotCurrency(saved)
        );
        return response;
    }

    @Transactional
    public CurrencyPairResponse createCurrencyPair(
            AuthenticatedUser actor,
            String baseCurrency,
            String quoteCurrency,
            int spotLagDays,
            int rateScale,
            BigDecimal marketReferenceRate,
            int maxToleranceBps,
            String status
    ) {
        String base = baseCurrency.trim().toUpperCase(Locale.ROOT);
        String quote = quoteCurrency.trim().toUpperCase(Locale.ROOT);
        if (base.equals(quote)) {
            throw businessViolation("Base currency and quote currency must be distinct.");
        }
        if (!currencyRepository.existsByCodeIgnoreCase(base)) {
            throw new ResourceNotFoundException("Base currency not found: " + base);
        }
        if (!currencyRepository.existsByCodeIgnoreCase(quote)) {
            throw new ResourceNotFoundException("Quote currency not found: " + quote);
        }
        validateMarketRefRate(marketReferenceRate);

        String symbol = base + "/" + quote;
        if (currencyPairRepository.existsBySymbol(symbol)) {
            throw conflict("Currency pair already exists: " + symbol);
        }

        Instant now = clock.instant();
        CurrencyPairEntity entity = new CurrencyPairEntity(
                UUID.randomUUID(),
                symbol,
                base,
                quote,
                spotLagDays,
                rateScale,
                marketReferenceRate,
                maxToleranceBps,
                parseStatus(status),
                now
        );
        CurrencyPairEntity saved = currencyPairRepository.saveAndFlush(entity);
        CurrencyPairResponse response = CurrencyPairResponse.from(saved);

        publishMutationEvents(
                actor,
                now,
                "REF_DATA_CREATED",
                "REF_DATA_CURRENCY_PAIR",
                saved.getPairId().toString(),
                saved.getPairId(),
                "ReferenceDataCurrencyPairCreated",
                null,
                snapshotPair(saved)
        );
        return response;
    }

    @Transactional
    public CurrencyPairResponse updateCurrencyPair(
            AuthenticatedUser actor,
            UUID pairId,
            int spotLagDays,
            int rateScale,
            BigDecimal marketReferenceRate,
            int maxToleranceBps,
            String status,
            long expectedVersion
    ) {
        CurrencyPairEntity entity = currencyPairRepository.findById(pairId)
                .orElseThrow(() -> new ResourceNotFoundException("Currency pair not found: " + pairId));
        assertVersionMatch(entity.getVersion(), expectedVersion, "Currency pair");
        validateMarketRefRate(marketReferenceRate);

        Map<String, Object> before = snapshotPair(entity);
        Instant now = clock.instant();
        entity.update(spotLagDays, rateScale, marketReferenceRate, maxToleranceBps, parseStatus(status), now);
        CurrencyPairEntity saved = currencyPairRepository.saveAndFlush(entity);
        CurrencyPairResponse response = CurrencyPairResponse.from(saved);

        publishMutationEvents(
                actor,
                now,
                "REF_DATA_UPDATED",
                "REF_DATA_CURRENCY_PAIR",
                saved.getPairId().toString(),
                saved.getPairId(),
                "ReferenceDataCurrencyPairUpdated",
                before,
                snapshotPair(saved)
        );
        return response;
    }

    @Transactional
    public CounterpartyResponse createCounterparty(
            AuthenticatedUser actor,
            String code,
            String legalName,
            String bicCode,
            String partyType,
            String riskRating,
            String status
    ) {
        String normalizedCode = code.trim().toUpperCase(Locale.ROOT);
        if (counterpartyRepository.existsByCodeIgnoreCase(normalizedCode)) {
            throw conflict("Counterparty already exists: " + normalizedCode);
        }
        String normalizedType = normalizePartyType(partyType);
        Instant now = clock.instant();
        CounterpartyEntity entity = new CounterpartyEntity(
                UUID.randomUUID(),
                normalizedCode,
                legalName.trim(),
                normalizeNullable(bicCode, true),
                normalizedType,
                normalizeNullable(riskRating, true),
                parseStatus(status),
                now
        );
        CounterpartyEntity saved = counterpartyRepository.saveAndFlush(entity);
        CounterpartyResponse response = CounterpartyResponse.from(saved);

        publishMutationEvents(
                actor,
                now,
                "REF_DATA_CREATED",
                "REF_DATA_COUNTERPARTY",
                saved.getCounterpartyId().toString(),
                saved.getCounterpartyId(),
                "ReferenceDataCounterpartyCreated",
                null,
                snapshotCounterparty(saved)
        );
        return response;
    }

    @Transactional
    public CounterpartyResponse updateCounterparty(
            AuthenticatedUser actor,
            UUID counterpartyId,
            String legalName,
            String bicCode,
            String partyType,
            String riskRating,
            String status,
            long expectedVersion
    ) {
        CounterpartyEntity entity = counterpartyRepository.findById(counterpartyId)
                .orElseThrow(() -> new ResourceNotFoundException("Counterparty not found: " + counterpartyId));
        assertVersionMatch(entity.getVersion(), expectedVersion, "Counterparty");
        String normalizedType = normalizePartyType(partyType);

        Map<String, Object> before = snapshotCounterparty(entity);
        Instant now = clock.instant();
        entity.update(
                legalName.trim(),
                normalizeNullable(bicCode, true),
                normalizedType,
                normalizeNullable(riskRating, true),
                parseStatus(status),
                now
        );
        CounterpartyEntity saved = counterpartyRepository.saveAndFlush(entity);
        CounterpartyResponse response = CounterpartyResponse.from(saved);

        publishMutationEvents(
                actor,
                now,
                "REF_DATA_UPDATED",
                "REF_DATA_COUNTERPARTY",
                saved.getCounterpartyId().toString(),
                saved.getCounterpartyId(),
                "ReferenceDataCounterpartyUpdated",
                before,
                snapshotCounterparty(saved)
        );
        return response;
    }

    @Transactional
    public HolidayResponse createHoliday(
            AuthenticatedUser actor,
            String currencyCode,
            String calendarCode,
            LocalDate holidayDate,
            String holidayName,
            String status
    ) {
        String normalizedCcy = currencyCode.trim().toUpperCase(Locale.ROOT);
        if (!currencyRepository.existsByCodeIgnoreCase(normalizedCcy)) {
            throw new ResourceNotFoundException("Currency not found: " + normalizedCcy);
        }
        if (holidayCalendarRepository.existsByCurrencyCodeAndHolidayDate(normalizedCcy, holidayDate)) {
            throw conflict("Holiday already exists for " + normalizedCcy + " on " + holidayDate);
        }

        Instant now = clock.instant();
        HolidayCalendarEntity entity = new HolidayCalendarEntity(
                UUID.randomUUID(),
                normalizedCcy,
                calendarCode.trim().toUpperCase(Locale.ROOT),
                holidayDate,
                holidayName.trim(),
                parseStatus(status),
                now
        );
        HolidayCalendarEntity saved = holidayCalendarRepository.saveAndFlush(entity);
        HolidayResponse response = HolidayResponse.from(saved);

        publishMutationEvents(
                actor,
                now,
                "REF_DATA_CREATED",
                "REF_DATA_HOLIDAY",
                saved.getHolidayId().toString(),
                saved.getHolidayId(),
                "ReferenceDataHolidayCreated",
                null,
                snapshotHoliday(saved)
        );
        return response;
    }

    @Transactional
    public HolidayResponse updateHoliday(
            AuthenticatedUser actor,
            UUID holidayId,
            String calendarCode,
            LocalDate holidayDate,
            String holidayName,
            String status,
            long expectedVersion
    ) {
        HolidayCalendarEntity entity = holidayCalendarRepository.findById(holidayId)
                .orElseThrow(() -> new ResourceNotFoundException("Holiday entry not found: " + holidayId));
        assertVersionMatch(entity.getVersion(), expectedVersion, "Holiday");

        if (holidayCalendarRepository.existsByCurrencyCodeAndHolidayDateAndHolidayIdNot(
                entity.getCurrencyCode(), holidayDate, holidayId)) {
            throw conflict("Holiday already exists for " + entity.getCurrencyCode() + " on " + holidayDate);
        }

        Map<String, Object> before = snapshotHoliday(entity);
        Instant now = clock.instant();
        entity.update(
                calendarCode.trim().toUpperCase(Locale.ROOT),
                holidayDate,
                holidayName.trim(),
                parseStatus(status),
                now
        );
        HolidayCalendarEntity saved = holidayCalendarRepository.saveAndFlush(entity);
        HolidayResponse response = HolidayResponse.from(saved);

        publishMutationEvents(
                actor,
                now,
                "REF_DATA_UPDATED",
                "REF_DATA_HOLIDAY",
                saved.getHolidayId().toString(),
                saved.getHolidayId(),
                "ReferenceDataHolidayUpdated",
                before,
                snapshotHoliday(saved)
        );
        return response;
    }

    private void publishMutationEvents(
            AuthenticatedUser actor,
            Instant now,
            String auditAction,
            String resourceType,
            String resourceId,
            UUID outboxAggregateId,
            String outboxEventType,
            Map<String, Object> before,
            Map<String, Object> after
    ) {
        String traceId = TraceCorrelationFilter.resolveCurrentTraceId(null);
        String actorRole = actor.roles().stream().sorted().findFirst().orElse("UNKNOWN");

        Map<String, Object> auditDiff = new LinkedHashMap<>();
        if (before != null) {
            auditDiff.put("before", before);
        }
        auditDiff.put("after", after);

        auditEventPublisher.publish(new AuditEventRecord(
                UUID.randomUUID(),
                now,
                actor.userId().toString(),
                actorRole,
                auditAction,
                resourceType,
                resourceId,
                AuditEventRecord.AuditOutcome.SUCCESS,
                traceId,
                auditDiff
        ));

        Map<String, Object> outboxPayload = new LinkedHashMap<>(after);
        outboxPayload.put("updatedBy", actor.userId().toString());
        outboxPayload.put("occurredAtUtc", now.toString());

        outboxEventWriter.write(OutboxEventPayload.v1(
                resourceType,
                outboxAggregateId,
                outboxEventType,
                outboxPayload
        ));
    }

    private static void assertVersionMatch(Long currentVersion, long expectedVersion, String label) {
        long actual = currentVersion == null ? 0L : currentVersion;
        if (!Objects.equals(actual, expectedVersion)) {
            throw new DomainException(
                    DomainErrorCategory.CONFLICT,
                    CommonErrorCode.CONCURRENT_MODIFICATION,
                    label + " was modified by another request. Reload and retry."
            );
        }
    }

    private static ReferenceDataStatus parseStatus(String rawStatus) {
        if (rawStatus == null || rawStatus.isBlank()) {
            return ReferenceDataStatus.ACTIVE;
        }
        try {
            return ReferenceDataStatus.valueOf(rawStatus.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw businessViolation("Invalid status value. Allowed values: ACTIVE, INACTIVE.");
        }
    }

    private static String normalizePartyType(String partyType) {
        String normalized = partyType == null ? "" : partyType.trim().toUpperCase(Locale.ROOT);
        if (!VALID_PARTY_TYPES.contains(normalized)) {
            throw businessViolation("Invalid counterparty partyType value.");
        }
        return normalized;
    }

    private static void validateMarketRefRate(BigDecimal marketReferenceRate) {
        if (marketReferenceRate == null) {
            return;
        }
        if (marketReferenceRate.compareTo(BigDecimal.ZERO) <= 0) {
            throw businessViolation("marketReferenceRate must be strictly positive when provided.");
        }
        if (marketReferenceRate.abs().compareTo(new BigDecimal("9999999999999.999999")) > 0) {
            throw businessViolation("marketReferenceRate exceeds maximum allowed value for NUMERIC(19,6).");
        }
    }

    private static String normalizeNullable(String value, boolean upperCase) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        return upperCase ? trimmed.toUpperCase(Locale.ROOT) : trimmed;
    }

    private static DomainException conflict(String message) {
        return new DomainException(
                DomainErrorCategory.CONFLICT,
                CommonErrorCode.CONCURRENT_MODIFICATION,
                message
        );
    }

    private static DomainException businessViolation(String message) {
        return new DomainException(
                DomainErrorCategory.UNPROCESSABLE_ENTITY,
                CommonErrorCode.BUSINESS_RULE_VIOLATION,
                message
        );
    }

    private static Map<String, Object> snapshotCurrency(CurrencyEntity entity) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("code", entity.getCode());
        map.put("name", entity.getName());
        map.put("decimalScale", entity.getDecimalScale());
        map.put("defaultCalendarCode", entity.getDefaultCalendarCode());
        map.put("status", entity.getStatus().name());
        map.put("version", entity.getVersion() == null ? 0L : entity.getVersion());
        return map;
    }

    private static Map<String, Object> snapshotPair(CurrencyPairEntity entity) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("pairId", entity.getPairId().toString());
        map.put("symbol", entity.getSymbol());
        map.put("spotLagDays", entity.getSpotLagDays());
        map.put("rateScale", entity.getRateScale());
        map.put("marketReferenceRate", entity.getMarketReferenceRate() == null ? null : entity.getMarketReferenceRate().toPlainString());
        map.put("maxToleranceBps", entity.getMaxToleranceBps());
        map.put("status", entity.getStatus().name());
        map.put("version", entity.getVersion() == null ? 0L : entity.getVersion());
        return map;
    }

    private static Map<String, Object> snapshotCounterparty(CounterpartyEntity entity) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("counterpartyId", entity.getCounterpartyId().toString());
        map.put("code", entity.getCode());
        map.put("legalName", entity.getLegalName());
        map.put("bicCode", entity.getBicCode());
        map.put("partyType", entity.getPartyType());
        map.put("riskRating", entity.getRiskRating());
        map.put("status", entity.getStatus().name());
        map.put("version", entity.getVersion() == null ? 0L : entity.getVersion());
        return map;
    }

    private static Map<String, Object> snapshotHoliday(HolidayCalendarEntity entity) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("holidayId", entity.getHolidayId().toString());
        map.put("currencyCode", entity.getCurrencyCode());
        map.put("calendarCode", entity.getCalendarCode());
        map.put("holidayDate", entity.getHolidayDate().toString());
        map.put("holidayName", entity.getHolidayName());
        map.put("status", entity.getStatus().name());
        map.put("version", entity.getVersion() == null ? 0L : entity.getVersion());
        return map;
    }
}
