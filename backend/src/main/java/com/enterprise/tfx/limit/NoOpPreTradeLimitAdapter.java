package com.enterprise.tfx.limit;

import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

// shortcut: MVP defers Counterparty Limit Engine per ADR-0004; replace with Wave 2B DatabasePreTradeLimitAdapter (FOR UPDATE + Fail-Closed).
@Component
@ConditionalOnProperty(name = "tfx.features.limit-check.enabled", havingValue = "false", matchIfMissing = true)
class NoOpPreTradeLimitAdapter implements PreTradeLimitPort {

    @Override
    public LimitCheckResult checkAndReserve(LimitCheckCommand command) {
        return LimitCheckResult.skippedMvp();
    }

    @Override
    public LimitCheckResult consume(UUID dealId) {
        return LimitCheckResult.skippedMvp();
    }

    @Override
    public LimitCheckResult release(UUID dealId) {
        return LimitCheckResult.skippedMvp();
    }
}
