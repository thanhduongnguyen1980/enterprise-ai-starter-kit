package com.enterprise.tfx.limit.infrastructure;

import com.enterprise.tfx.limit.LimitCheckCommand;
import com.enterprise.tfx.limit.LimitCheckResult;
import com.enterprise.tfx.limit.PreTradeLimitPort;
import com.enterprise.tfx.limit.domain.CounterpartyLimitEntity;
import com.enterprise.tfx.limit.domain.LimitBreachEventEntity;
import com.enterprise.tfx.limit.domain.LimitUtilizationEntity;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Wave 2B: Database-backed Pre-Trade Counterparty Limit Engine.
 * Uses pessimistic locking in deterministic order (counterparty_limits -> limit_utilizations)
 * and persists breach/outage audit rows independently via {@link LimitBreachEventWriter}.
 */
@Component
@ConditionalOnProperty(name = "tfx.features.limit-check.enabled", havingValue = "true")
public class DatabasePreTradeLimitAdapter implements PreTradeLimitPort {

    private static final Logger log = LoggerFactory.getLogger(DatabasePreTradeLimitAdapter.class);
    private static final String BASE_CURRENCY = "VND";
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal MAX_AMOUNT_19_4 = new BigDecimal("999999999999999.9999");

    private final CounterpartyLimitRepository limitRepository;
    private final LimitUtilizationRepository utilizationRepository;
    private final LimitBreachEventWriter breachEventWriter;
    private final ReferenceDataAdapter referenceDataAdapter;
    private final Clock clock;

    public DatabasePreTradeLimitAdapter(
            CounterpartyLimitRepository limitRepository,
            LimitUtilizationRepository utilizationRepository,
            LimitBreachEventWriter breachEventWriter,
            ReferenceDataAdapter referenceDataAdapter,
            Clock clock
    ) {
        this.limitRepository = limitRepository;
        this.utilizationRepository = utilizationRepository;
        this.breachEventWriter = breachEventWriter;
        this.referenceDataAdapter = referenceDataAdapter;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public LimitCheckResult checkAndReserve(LimitCheckCommand command) {
        Instant now = clock.instant();
        log.debug("checkAndReserve: dealId={}, counterpartyId={}, currency={}",
                command.dealId(), command.counterpartyId(), command.exposureCurrency());

        BigDecimal requestedAmountVnd = null;
        try {
            // Deterministic lock order: counterparty_limits first, then limit_utilizations ordered by utilizationId.
            List<CounterpartyLimitEntity> limits = limitRepository.findActiveLimitsWithLock(
                    command.counterpartyId(), CounterpartyLimitEntity.LimitStatus.ACTIVE
            );

            if (limits.isEmpty()) {
                log.warn("No active limits found for counterpartyId={}", command.counterpartyId());
                recordBreachSafe(command, LimitBreachEventEntity.BreachType.UNAVAILABLE,
                        "No active limits configured for counterparty", null, null, null, now);
                return LimitCheckResult.unavailable("No active limits configured for counterparty");
            }

            // Most specific tier first (ORDER BY tier DESC, limitId ASC).
            CounterpartyLimitEntity effectiveLimit = limits.get(0);
            BigDecimal limitAmountVnd = effectiveLimit.getLimitAmountVnd();

            // Idempotent guard: check if this deal already holds a utilization record.
            Optional<LimitUtilizationEntity> existingOpt = utilizationRepository.findByDealIdWithLock(command.dealId());
            if (existingOpt.isPresent()) {
                LimitUtilizationEntity existing = existingOpt.get();
                if (existing.getStatus() == LimitUtilizationEntity.UtilizationStatus.RESERVED) {
                    return LimitCheckResult.reserved(
                            "Existing reservation retained: " + existing.getReservedAmountVnd().toPlainString() + " VND");
                }
                if (existing.getStatus() == LimitUtilizationEntity.UtilizationStatus.CONSUMED) {
                    return LimitCheckResult.consumed(
                            "Deal limit already consumed: " + existing.getConsumedAmountVnd().toPlainString() + " VND");
                }
            }

            requestedAmountVnd = convertToVnd(command.exposureAmount(), command.exposureCurrency());
            if (requestedAmountVnd == null) {
                log.error("Failed to convert {} {} to VND for dealId={}",
                        command.exposureAmount(), command.exposureCurrency(), command.dealId());
                recordBreachSafe(command, LimitBreachEventEntity.BreachType.UNAVAILABLE,
                        "Currency conversion failed or exceeded NUMERIC(19,4)", null, limitAmountVnd, null, now);
                return LimitCheckResult.unavailable("Currency conversion failed or exceeded supported range");
            }

            List<LimitUtilizationEntity> utilizations = utilizationRepository.findActiveUtilizationsByCounterpartyWithLock(
                    command.counterpartyId(),
                    List.of(LimitUtilizationEntity.UtilizationStatus.RESERVED,
                            LimitUtilizationEntity.UtilizationStatus.CONSUMED)
            );

            BigDecimal currentUtilizationVnd = utilizations.stream()
                    .map(u -> u.getReservedAmountVnd().add(u.getConsumedAmountVnd()))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal newTotalUtilizationVnd = currentUtilizationVnd.add(requestedAmountVnd);
            BigDecimal availableLimitVnd = limitAmountVnd.subtract(currentUtilizationVnd);

            if (newTotalUtilizationVnd.compareTo(limitAmountVnd) > 0) {
                log.warn("Limit EXCEEDED: dealId={}, counterpartyId={}, requestedVnd={}, availableVnd={}, limitVnd={}",
                        command.dealId(), command.counterpartyId(),
                        requestedAmountVnd.toPlainString(), availableLimitVnd.toPlainString(), limitAmountVnd.toPlainString());
                recordBreachSafe(command, LimitBreachEventEntity.BreachType.EXCEEDED,
                        "Counterparty limit exceeded", requestedAmountVnd, limitAmountVnd, currentUtilizationVnd, now);
                return LimitCheckResult.exceeded(
                        "Counterparty limit exceeded: requested " + requestedAmountVnd.toPlainString()
                                + " VND, available " + availableLimitVnd.toPlainString() + " VND");
            }

            BigDecimal warningThresholdVnd = limitAmountVnd
                    .multiply(effectiveLimit.getWarningThresholdPct())
                    .divide(HUNDRED, 4, RoundingMode.HALF_UP);
            if (newTotalUtilizationVnd.compareTo(warningThresholdVnd) >= 0) {
                log.warn("Limit WARNING: dealId={}, counterpartyId={}, utilizationVnd={}, warningThresholdVnd={}, limitVnd={}",
                        command.dealId(), command.counterpartyId(),
                        newTotalUtilizationVnd.toPlainString(), warningThresholdVnd.toPlainString(),
                        limitAmountVnd.toPlainString());
                recordBreachSafe(command, LimitBreachEventEntity.BreachType.WARNING,
                        "Counterparty limit warning threshold reached", requestedAmountVnd, limitAmountVnd,
                        currentUtilizationVnd, now);
            }

            LimitUtilizationEntity utilization = existingOpt.orElseGet(() -> new LimitUtilizationEntity(
                    UUID.randomUUID(),
                    command.counterpartyId(),
                    command.dealId(),
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    LimitUtilizationEntity.UtilizationStatus.RESERVED,
                    now
            ));
            utilization.update(
                    requestedAmountVnd,
                    BigDecimal.ZERO,
                    LimitUtilizationEntity.UtilizationStatus.RESERVED,
                    now
            );
            utilizationRepository.saveAndFlush(utilization);

            log.info("Limit RESERVED: dealId={}, counterpartyId={}, reservedVnd={}, utilizationVnd={}/{}",
                    command.dealId(), command.counterpartyId(),
                    requestedAmountVnd.toPlainString(), newTotalUtilizationVnd.toPlainString(),
                    limitAmountVnd.toPlainString());

            return LimitCheckResult.reserved(
                    "Reserved " + requestedAmountVnd.toPlainString() + " VND of "
                            + limitAmountVnd.toPlainString() + " VND limit");
        } catch (CannotAcquireLockException e) {
            log.error("Lock timeout on limit check for dealId={}, counterpartyId={}",
                    command.dealId(), command.counterpartyId(), e);
            recordBreachSafe(command, LimitBreachEventEntity.BreachType.UNAVAILABLE,
                    "Lock timeout: limit service unavailable", requestedAmountVnd, null, null, now);
            return LimitCheckResult.unavailable("Limit service temporarily unavailable (lock timeout)");
        } catch (DataAccessException e) {
            log.error("Database error on limit check for dealId={}, counterpartyId={}",
                    command.dealId(), command.counterpartyId(), e);
            recordBreachSafe(command, LimitBreachEventEntity.BreachType.UNAVAILABLE,
                    "Database error: limit service unavailable", requestedAmountVnd, null, null, now);
            return LimitCheckResult.unavailable("Limit service temporarily unavailable");
        }
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public LimitCheckResult consume(UUID dealId) {
        Instant now = clock.instant();
        log.debug("consume: dealId={}", dealId);

        try {
            Optional<LimitUtilizationEntity> optUnordered = utilizationRepository.findByDealId(dealId);
            if (optUnordered.isEmpty()) {
                log.warn("No utilization found for dealId={} on consume", dealId);
                return LimitCheckResult.unavailable("No limit reservation found for deal");
            }
            // Acquire counterparty limit lock first to maintain identical lock ordering with checkAndReserve.
            limitRepository.findActiveLimitsWithLock(
                    optUnordered.get().getCounterpartyId(), CounterpartyLimitEntity.LimitStatus.ACTIVE
            );

            Optional<LimitUtilizationEntity> optUtilization = utilizationRepository.findByDealIdWithLock(dealId);
            if (optUtilization.isEmpty()) {
                return LimitCheckResult.unavailable("No limit reservation found for deal");
            }

            LimitUtilizationEntity utilization = optUtilization.get();
            if (utilization.getStatus() == LimitUtilizationEntity.UtilizationStatus.CONSUMED) {
                return LimitCheckResult.consumed("Already consumed");
            }
            if (utilization.getStatus() == LimitUtilizationEntity.UtilizationStatus.RELEASED) {
                log.warn("Cannot consume RELEASED limit utilization for dealId={}", dealId);
                return LimitCheckResult.unavailable("Limit reservation was already released");
            }

            BigDecimal amountToConsume = utilization.getReservedAmountVnd();
            utilization.update(
                    BigDecimal.ZERO,
                    amountToConsume,
                    LimitUtilizationEntity.UtilizationStatus.CONSUMED,
                    now
            );
            utilizationRepository.saveAndFlush(utilization);

            log.info("Limit CONSUMED: dealId={}, consumedVnd={}", dealId, amountToConsume.toPlainString());
            return LimitCheckResult.consumed("Consumed " + amountToConsume.toPlainString() + " VND");
        } catch (CannotAcquireLockException e) {
            log.error("Lock timeout on limit consume for dealId={}", dealId, e);
            return LimitCheckResult.unavailable("Limit service temporarily unavailable (lock timeout)");
        } catch (DataAccessException e) {
            log.error("Database error on limit consume for dealId={}", dealId, e);
            return LimitCheckResult.unavailable("Limit service temporarily unavailable");
        }
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public LimitCheckResult release(UUID dealId) {
        Instant now = clock.instant();
        log.debug("release: dealId={}", dealId);

        try {
            Optional<LimitUtilizationEntity> optUnordered = utilizationRepository.findByDealId(dealId);
            if (optUnordered.isEmpty()) {
                log.warn("No utilization found for dealId={} on release", dealId);
                return LimitCheckResult.unavailable("No limit reservation found for deal");
            }
            // Acquire counterparty limit lock first to maintain identical lock ordering with checkAndReserve.
            limitRepository.findActiveLimitsWithLock(
                    optUnordered.get().getCounterpartyId(), CounterpartyLimitEntity.LimitStatus.ACTIVE
            );

            Optional<LimitUtilizationEntity> optUtilization = utilizationRepository.findByDealIdWithLock(dealId);
            if (optUtilization.isEmpty()) {
                return LimitCheckResult.unavailable("No limit reservation found for deal");
            }

            LimitUtilizationEntity utilization = optUtilization.get();
            if (utilization.getStatus() == LimitUtilizationEntity.UtilizationStatus.RELEASED) {
                return LimitCheckResult.released("Already released");
            }

            BigDecimal releasedAmountVnd = utilization.getReservedAmountVnd().add(utilization.getConsumedAmountVnd());
            utilization.update(
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    LimitUtilizationEntity.UtilizationStatus.RELEASED,
                    now
            );
            utilizationRepository.saveAndFlush(utilization);

            log.info("Limit RELEASED: dealId={}, releasedVnd={}", dealId, releasedAmountVnd.toPlainString());
            return LimitCheckResult.released("Released " + releasedAmountVnd.toPlainString() + " VND");
        } catch (CannotAcquireLockException e) {
            log.error("Lock timeout on limit release for dealId={}", dealId, e);
            return LimitCheckResult.unavailable("Limit service temporarily unavailable (lock timeout)");
        } catch (DataAccessException e) {
            log.error("Database error on limit release for dealId={}", dealId, e);
            return LimitCheckResult.unavailable("Limit service temporarily unavailable");
        }
    }

    private BigDecimal convertToVnd(BigDecimal amount, String fromCurrency) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0 || fromCurrency == null || fromCurrency.isBlank()) {
            return null;
        }
        BigDecimal converted;
        if (BASE_CURRENCY.equals(fromCurrency)) {
            converted = amount.setScale(4, RoundingMode.HALF_UP);
        } else {
            Optional<BigDecimal> rateOpt = referenceDataAdapter.findActiveVndReferenceRate(fromCurrency);
            if (rateOpt.isEmpty() || rateOpt.get().compareTo(BigDecimal.ZERO) <= 0) {
                log.warn("No positive VND reference rate found for currency={}", fromCurrency);
                return null;
            }
            converted = amount.multiply(rateOpt.get()).setScale(4, RoundingMode.HALF_UP);
        }
        if (converted.abs().compareTo(MAX_AMOUNT_19_4) > 0) {
            log.warn("Converted VND exposure exceeds NUMERIC(19,4) max for currency={}", fromCurrency);
            return null;
        }
        return converted;
    }

    private void recordBreachSafe(
            LimitCheckCommand command,
            LimitBreachEventEntity.BreachType breachType,
            String detail,
            BigDecimal requestedAmountVnd,
            BigDecimal limitAmountVnd,
            BigDecimal currentUtilizationVnd,
            Instant now
    ) {
        BigDecimal availableVnd = (limitAmountVnd != null && currentUtilizationVnd != null)
                ? limitAmountVnd.subtract(currentUtilizationVnd)
                : BigDecimal.ZERO;
        try {
            breachEventWriter.recordIndependent(
                    command.counterpartyId(),
                    command.dealId(),
                    breachType,
                    requestedAmountVnd,
                    availableVnd,
                    currentUtilizationVnd,
                    limitAmountVnd,
                    null,
                    detail,
                    now
            );
        } catch (DataAccessException ex) {
            log.error("Failed to persist independent limit_breach_event: breachType={}, dealId={}",
                    breachType, command.dealId(), ex);
        }
    }
}
