package com.enterprise.tfx.limit.infrastructure;

import com.enterprise.tfx.limit.domain.LimitBreachEventEntity;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes immutable limit breach/warning/outage events in an independent transaction
 * so audit records survive parent transaction rollbacks and PostgreSQL 25P02 aborted states.
 */
@Component
public class LimitBreachEventWriter {

    private static final Logger log = LoggerFactory.getLogger(LimitBreachEventWriter.class);
    private static final int MAX_REASON_LENGTH = 512;

    private final LimitBreachEventRepository breachEventRepository;

    public LimitBreachEventWriter(LimitBreachEventRepository breachEventRepository) {
        this.breachEventRepository = breachEventRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordIndependent(
            UUID counterpartyId,
            UUID dealId,
            LimitBreachEventEntity.BreachType breachType,
            BigDecimal requestedAmountVnd,
            BigDecimal availableLimitVnd,
            BigDecimal currentUtilizationVnd,
            BigDecimal limitAmountVnd,
            UUID overrideUserId,
            String detail,
            Instant occurredAtUtc
    ) {
        String safeDetail = truncate(detail, MAX_REASON_LENGTH);
        LimitBreachEventEntity entity = new LimitBreachEventEntity(
                UUID.randomUUID(),
                counterpartyId,
                dealId,
                breachType,
                requestedAmountVnd != null ? requestedAmountVnd : BigDecimal.ZERO,
                availableLimitVnd != null ? availableLimitVnd : BigDecimal.ZERO,
                currentUtilizationVnd != null ? currentUtilizationVnd : BigDecimal.ZERO,
                limitAmountVnd != null ? limitAmountVnd : BigDecimal.ZERO,
                overrideUserId,
                safeDetail,
                occurredAtUtc
        );
        breachEventRepository.saveAndFlush(entity);
        log.info("Recorded limit_breach_event: breachType={}, dealId={}, counterpartyId={}",
                breachType, dealId, counterpartyId);
    }

    private static String truncate(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }
}
