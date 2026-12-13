package com.enterprise.tfx.limit.application;

import com.enterprise.tfx.limit.domain.LimitCheckCommand;
import com.enterprise.tfx.limit.domain.LimitCheckResult;
import java.util.UUID;

/**
 * Architecture-ready boundary for Pre-Trade Counterparty Limit checks (ADR-0004).
 * MVP uses NoOpPreTradeLimitAdapter returning explicit SKIPPED_MVP; Wave 2B plugs in the real DB-locked engine.
 */
public interface PreTradeLimitPort {

    LimitCheckResult checkAndReserve(LimitCheckCommand command);

    LimitCheckResult consume(UUID dealId);

    LimitCheckResult release(UUID dealId);
}
