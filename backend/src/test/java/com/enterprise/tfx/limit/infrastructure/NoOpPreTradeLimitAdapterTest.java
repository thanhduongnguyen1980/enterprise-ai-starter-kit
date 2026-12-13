package com.enterprise.tfx.limit.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.enterprise.tfx.limit.domain.LimitCheckCommand;
import com.enterprise.tfx.limit.domain.LimitCheckResult;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NoOpPreTradeLimitAdapterTest {

    private final NoOpPreTradeLimitAdapter adapter = new NoOpPreTradeLimitAdapter();

    @Test
    void returnsExplicitSkippedMvpInsteadOfFalselyClaimingPassed() {
        LimitCheckCommand command = new LimitCheckCommand(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "FX_SPOT",
                "VND",
                new BigDecimal("25000000000"),
                LocalDate.of(2026, 12, 14)
        );

        LimitCheckResult result = adapter.checkAndReserve(command);

        assertThat(result.decision()).isEqualTo(LimitCheckResult.LimitDecision.SKIPPED_MVP);
        assertThat(result.detail()).contains("Wave 2B");
    }
}
