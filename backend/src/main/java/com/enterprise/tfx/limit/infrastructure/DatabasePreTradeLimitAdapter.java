package com.enterprise.tfx.limit.infrastructure;

import com.enterprise.tfx.limit.LimitCheckCommand;
import com.enterprise.tfx.limit.LimitCheckResult;
import com.enterprise.tfx.limit.PreTradeLimitPort;
import com.enterprise.tfx.limit.domain.CounterpartyLimitEntity;
import com.enterprise.tfx.limit.domain.LimitBreachEventEntity;
import com.enterprise.tfx.limit.domain.LimitUtilizationEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.enterprise.tfx.limit.LimitCheckResult.LimitDecision.*;

/**
 * Wave 2B: Database-backed Pre-Trade Counterparty Limit Engine.
 */
@Component
@ConditionalOnProperty(name = "tfx.features.limit-check.enabled", havingValue = "true")
public class DatabasePreTradeLimitAdapter implements PreTradeLimitPort {

    private static final Logger log = LoggerFactory.getLogger(DatabasePreTradeLimitAdapter.class);
    private static final int LOCK_TIMEOUT_MS = 5000;
    private static final String BASE_CURRENCY = "VND";

    private final CounterpartyLimitRepository limitRepository;
    private final LimitUtilizationRepository utilizationRepository;
    private final LimitBreachEventRepository breachEventRepository;
    private final ReferenceDataAdapter referenceDataAdapter;
    private final Clock clock;

    public DatabasePreTradeLimitAdapter(
            CounterpartyLimitRepository limitRepository,
            LimitUtilizationRepository utilizationRepository,
            LimitBreachEventRepository breachEventRepository,
            ReferenceDataAdapter referenceDataAdapter,
            Clock clock
    ) {
        this.limitRepository = limitRepository;
        this.utilizationRepository = utilizationRepository;
        this.breachEventRepository = breachEventRepository;
        this.referenceDataAdapter = referenceDataAdapter;
        this.clock = clock;
    }


    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public LimitCheckResult checkAndReserve(LimitCheckCommand command) {
        log.debug("checkAndReserve: dealId={}, counterpartyId={}, amount={} {}", command.dealId(), command.counterpartyId(), command.exposureAmount(), command.exposureCurrency());

        try {
            List<CounterpartyLimitEntity> limits = limitRepository.findActiveLimitsWithLock(
                    command.counterpartyId(), CounterpartyLimitEntity.LimitStatus.ACTIVE
            );

            if (limits.isEmpty()) {
                log.warn("No active limits found for counterpartyId={}", command.counterpartyId());
                recordBreach(command, UNAVAILABLE, "No active limits configured for counterparty");
                return LimitCheckResult.unavailable("No active limits configured for counterparty");
            }

            CounterpartyLimitEntity effectiveLimit = limits.get(0);
            BigDecimal limitAmountVnd = effectiveLimit.getLimitAmountVnd();

            List<LimitUtilizationEntity> utilizations = utilizationRepository.findActiveUtilizationsByCounterpartyWithLock(
                    command.counterpartyId(),
                    List.of(LimitUtilizationEntity.UtilizationStatus.RESERVED, LimitUtilizationEntity.UtilizationStatus.CONSUMED)
            );

            BigDecimal currentUtilizationVnd = utilizations.stream()
                    .map(u -> u.getReservedAmountVnd().add(u.getConsumedAmountVnd()))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal requestedAmountVnd = convertToVnd(command.exposureAmount(), command.exposureCurrency(), command.tradeDate());
            if (requestedAmountVnd == null) {
                log.error("Failed to convert {} {} to VND for dealId={}", command.exposureAmount(), command.exposureCurrency(), command.dealId());
                recordBreach(command, UNAVAILABLE, "Currency conversion failed");
                return LimitCheckResult.unavailable("Currency conversion failed");
            }

            BigDecimal newTotalUtilizationVnd = currentUtilizationVnd.add(requestedAmountVnd);
            BigDecimal availableLimitVnd = limitAmountVnd.subtract(currentUtilizationVnd);

            if (newTotalUtilizationVnd.compareTo(limitAmountVnd) > 0) {
                log.warn("Limit EXCEEDED: dealId={}, counterpartyId={}, requestedVnd={}, availableVnd={}, limitVnd={}",
                        command.dealId(), command.counterpartyId(), requestedAmountVnd, availableLimitVnd, limitAmountVnd);
                recordBreach(command, EXCEEDED, "Counterparty limit exceeded", limitAmountVnd, currentUtilizationVnd);
                return LimitCheckResult.exceeded("Counterparty limit exceeded: requested " + requestedAmountVnd + " VND, available " + availableLimitVnd + " VND");
            }

            BigDecimal warningThresholdVnd = limitAmountVnd.multiply(effectiveLimit.getWarningThresholdPct()).divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
            if (newTotalUtilizationVnd.compareTo(warningThresholdVnd) >= 0) {
                log.warn("Limit WARNING: dealId={}, counterpartyId={}, utilizationVnd={}, warningThresholdVnd={}, limitVnd={}",
                        command.dealId(), command.counterpartyId(), newTotalUtilizationVnd, warningThresholdVnd, limitAmountVnd);
                recordBreach(command, WARNING, "Counterparty limit warning threshold reached", limitAmountVnd, currentUtilizationVnd);
            }

            LimitUtilizationEntity utilization = new LimitUtilizationEntity(
                    UUID.randomUUID(),
                    command.counterpartyId(),
                    command.dealId(),
                    requestedAmountVnd,
                    BigDecimal.ZERO,
                    LimitUtilizationEntity.UtilizationStatus.RESERVED,
                    clock.instant()
            );
            utilizationRepository.save(utilization);

            log.info("Limit RESERVED: dealId={}, counterpartyId={}, reservedVnd={}, utilizationVnd={}/{}",
                    command.dealId(), command.counterpartyId(), requestedAmountVnd, newTotalUtilizationVnd, limitAmountVnd);

            return new LimitCheckResult(RESERVED,
                    "Reserved " + requestedAmountVnd + " VND of " + limitAmountVnd + " VND limit");


    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public LimitCheckResult consume(UUID dealId) {
        log.debug("consume: dealId={}", dealId);

        try {
            Optional<LimitUtilizationEntity> optUtilization = utilizationRepository.findByDealIdWithLock(dealId);
            if (optUtilization.isEmpty()) {
                log.warn("No utilization found for dealId={} on consume", dealId);
                return LimitCheckResult.unavailable("No limit reservation found for deal");
            }

            LimitUtilizationEntity utilization = optUtilization.get();

            if (utilization.getStatus() != LimitUtilizationEntity.UtilizationStatus.RESERVED) {
                log.warn("Utilization for dealId={} is not RESERVED (status={})", dealId, utilization.getStatus());
                return new LimitCheckResult(CONSUMED, "Already consumed or released");
            }

            utilization.update(
                    BigDecimal.ZERO,
                    utilization.getReservedAmountVnd(),
                    LimitUtilizationEntity.UtilizationStatus.CONSUMED,
                    clock.instant()
            );
            utilizationRepository.save(utilization);

            log.info("Limit CONSUMED: dealId={}, consumedVnd={}", dealId, utilization.getConsumedAmountVnd());
            return new LimitCheckResult(CONSUMED, "Consumed " + utilization.getConsumedAmountVnd() + " VND");

        } catch (CannotAcquireLockException e) {
            log.error("Lock timeout on limit consume for dealId={}", dealId, e);
            return LimitCheckResult.unavailable("Limit service temporarily unavailable (lock timeout)");
        } catch (DataAccessException e) {
            log.error("Database error on limit consume for dealId={}", dealId, e);
            return LimitCheckResult.unavailable("Limit service temporarily unavailable");
        } catch (Exception e) {
            log.error("Unexpected error on limit consume for dealId={}", dealId, e);
            return LimitCheckResult.unavailable("Limit service temporarily unavailable");
        }
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public LimitCheckResult release(UUID dealId) {
        log.debug("release: dealId={}", dealId);

        try {
            Optional<LimitUtilizationEntity> optUtilization = utilizationRepository.findByDealIdWithLock(dealId);
            if (optUtilization.isEmpty()) {
                log.warn("No utilization found for dealId={} on release", dealId);
                return LimitCheckResult.unavailable("No limit reservation found for deal");
            }

            LimitUtilizationEntity utilization = optUtilization.get();

            if (utilization.getStatus() == LimitUtilizationEntity.UtilizationStatus.RELEASED) {
                log.warn("Utilization for dealId={} already RELEASED", dealId);
                return new LimitCheckResult(RELEASED, "Already released");
            }

            BigDecimal releasedAmountVnd = utilization.getReservedAmountVnd().add(utilization.getConsumedAmountVnd());

            utilization.update(
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    LimitUtilizationEntity.UtilizationStatus.RELEASED,
                    clock.instant()
            );

    private BigDecimal convertToVnd(BigDecimal amount, String fromCurrency, java.time.LocalDate tradeDate) {
        if (BASE_CURRENCY.equals(fromCurrency)) {
            return amount.setScale(4, RoundingMode.HALF_UP);
        }

        Optional<BigDecimal> rateOpt = referenceDataAdapter.findActiveVndReferenceRate(fromCurrency);
        if (rateOpt.isEmpty()) {
            log.warn("No VND reference rate found for currency: {}", fromCurrency);
            return null;
        }

        BigDecimal rate = rateOpt.get();
        return amount.multiply(rate).setScale(4, RoundingMode.HALF_UP);
    }

    private void recordBreach(LimitCheckCommand command, LimitCheckResult.LimitDecision decision, String detail) {
        recordBreach(command, decision, detail, null, null);
    }

    private void recordBreach(LimitCheckCommand command, LimitCheckResult.LimitDecision decision, String detail,
                              BigDecimal limitAmountVnd, BigDecimal currentUtilizationVnd) {
        try {
            BigDecimal requestedAmountVnd = convertToVnd(command.exposureAmount(), command.exposureCurrency(), command.tradeDate());
            BigDecimal availableVnd = (limitAmountVnd != null && currentUtilizationVnd != null)
                    ? limitAmountVnd.subtract(currentUtilizationVnd)
                    : BigDecimal.ZERO;

            LimitBreachEventEntity breach = new LimitBreachEventEntity(
                    UUID.randomUUID(),
                    command.counterpartyId(),
                    command.dealId(),
                    LimitBreachEventEntity.BreachType.valueOf(decision.name()),
                    requestedAmountVnd != null ? requestedAmountVnd : BigDecimal.ZERO,
                    availableVnd,
                    currentUtilizationVnd != null ? currentUtilizationVnd : BigDecimal.ZERO,
                    limitAmountVnd != null ? limitAmountVnd : BigDecimal.ZERO,
                    null,
                    detail,
                    clock.instant()
            );
            breachEventRepository.save(breach);
        } catch (Exception e) {
            log.error("Failed to record limit breach event for dealId={}", command.dealId(), e);
        }
    }
}
            utilizationRepository.save(utilization);

            log.info("Limit RELEASED: dealId={}, releasedVnd={}", dealId, releasedAmountVnd);
            return new LimitCheckResult(RELEASED, "Released " + releasedAmountVnd + " VND");

        } catch (CannotAcquireLockException e) {
            log.error("Lock timeout on limit release for dealId={}", dealId, e);
            return LimitCheckResult.unavailable("Limit service temporarily unavailable (lock timeout)");
        } catch (DataAccessException e) {
            log.error("Database error on limit release for dealId={}", dealId, e);
            return LimitCheckResult.unavailable("Limit service temporarily unavailable");
        } catch (Exception e) {
            log.error("Unexpected error on limit release for dealId={}", dealId, e);
            return LimitCheckResult.unavailable("Limit service temporarily unavailable");
        }
    }
        } catch (CannotAcquireLockException e) {
            log.error("Lock timeout on limit check for dealId={}, counterpartyId={}", command.dealId(), command.counterpartyId(), e);
            recordBreach(command, UNAVAILABLE, "Lock timeout: limit service unavailable");
            return LimitCheckResult.unavailable("Limit service temporarily unavailable (lock timeout)");
        } catch (DataAccessException e) {
            log.error("Database error on limit check for dealId={}, counterpartyId={}", command.dealId(), command.counterpartyId(), e);
            recordBreach(command, UNAVAILABLE, "Database error: limit service unavailable");
            return LimitCheckResult.unavailable("Limit service temporarily unavailable");
        } catch (Exception e) {
            log.error("Unexpected error on limit check for dealId={}, counterpartyId={}", command.dealId(), command.counterpartyId(), e);
            recordBreach(command, UNAVAILABLE, "Unexpected error: limit service unavailable");
            return LimitCheckResult.unavailable("Limit service temporarily unavailable");
        }
    }