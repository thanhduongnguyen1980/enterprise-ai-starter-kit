package com.enterprise.tfx.limit.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.enterprise.tfx.limit.LimitCheckCommand;
import com.enterprise.tfx.limit.LimitCheckResult;
import com.enterprise.tfx.limit.domain.CounterpartyLimitEntity;
import com.enterprise.tfx.limit.domain.LimitBreachEventEntity;
import com.enterprise.tfx.limit.domain.LimitUtilizationEntity;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;

class DatabasePreTradeLimitAdapterTest {

    private static final Instant NOW = Instant.parse("2026-12-19T03:00:00Z");
    private static final UUID CPTY_ID = UUID.fromString("70000000-0000-4000-8000-000000000001");
    private static final UUID DEAL_ID = UUID.fromString("80000000-0000-4000-8000-000000000001");

    private CounterpartyLimitRepository limitRepository;
    private LimitUtilizationRepository utilizationRepository;
    private LimitBreachEventWriter breachEventWriter;
    private ReferenceDataAdapter referenceDataAdapter;
    private DatabasePreTradeLimitAdapter adapter;

    @BeforeEach
    void setUp() {
        limitRepository = mock(CounterpartyLimitRepository.class);
        utilizationRepository = mock(LimitUtilizationRepository.class);
        breachEventWriter = mock(LimitBreachEventWriter.class);
        referenceDataAdapter = mock(ReferenceDataAdapter.class);
        adapter = new DatabasePreTradeLimitAdapter(
                limitRepository,
                utilizationRepository,
                breachEventWriter,
                referenceDataAdapter,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void reservesWhenWithinLimitAndRecordsWarningWhenThresholdReached() {
        CounterpartyLimitEntity limit = new CounterpartyLimitEntity(
                UUID.randomUUID(), CPTY_ID, 4, "VND",
                new BigDecimal("1000000000.0000"), new BigDecimal("80.00"),
                CounterpartyLimitEntity.LimitStatus.ACTIVE, NOW
        );
        when(limitRepository.findActiveLimitsWithLock(CPTY_ID, CounterpartyLimitEntity.LimitStatus.ACTIVE))
                .thenReturn(List.of(limit));
        when(utilizationRepository.findByDealIdWithLock(DEAL_ID)).thenReturn(Optional.empty());
        when(utilizationRepository.findActiveUtilizationsByCounterpartyWithLock(eq(CPTY_ID), any()))
                .thenReturn(List.of());
        when(referenceDataAdapter.findActiveVndReferenceRate("USD"))
                .thenReturn(Optional.of(new BigDecimal("25000.000000")));

        LimitCheckCommand command = new LimitCheckCommand(
                DEAL_ID, CPTY_ID, "FX_SPOT", "USD", new BigDecimal("35000.00"), LocalDate.of(2026, 12, 19)
        );
        LimitCheckResult result = adapter.checkAndReserve(command);

        assertThat(result.decision()).isEqualTo(LimitCheckResult.LimitDecision.RESERVED);
        assertThat(result.detail()).contains("875000000.0000");
        verify(utilizationRepository).saveAndFlush(any(LimitUtilizationEntity.class));
        verify(breachEventWriter).recordIndependent(
                eq(CPTY_ID), eq(DEAL_ID), eq(LimitBreachEventEntity.BreachType.WARNING),
                eq(new BigDecimal("875000000.0000")), eq(new BigDecimal("1000000000.0000")),
                eq(BigDecimal.ZERO), eq(new BigDecimal("1000000000.0000")), isNull(), any(), eq(NOW)
        );
    }

    @Test
    void returnsExceededAndPersistsIndependentBreachEvent() {
        CounterpartyLimitEntity limit = new CounterpartyLimitEntity(
                UUID.randomUUID(), CPTY_ID, 4, "VND",
                new BigDecimal("100000000.0000"), new BigDecimal("80.00"),
                CounterpartyLimitEntity.LimitStatus.ACTIVE, NOW
        );
        when(limitRepository.findActiveLimitsWithLock(CPTY_ID, CounterpartyLimitEntity.LimitStatus.ACTIVE))
                .thenReturn(List.of(limit));
        when(utilizationRepository.findByDealIdWithLock(DEAL_ID)).thenReturn(Optional.empty());
        when(utilizationRepository.findActiveUtilizationsByCounterpartyWithLock(eq(CPTY_ID), any()))
                .thenReturn(List.of());

        LimitCheckCommand command = new LimitCheckCommand(
                DEAL_ID, CPTY_ID, "FX_SPOT", "VND", new BigDecimal("150000000.0000"), LocalDate.of(2026, 12, 19)
        );
        LimitCheckResult result = adapter.checkAndReserve(command);

        assertThat(result.decision()).isEqualTo(LimitCheckResult.LimitDecision.EXCEEDED);
        verify(utilizationRepository, never()).saveAndFlush(any());
        verify(breachEventWriter).recordIndependent(
                eq(CPTY_ID), eq(DEAL_ID), eq(LimitBreachEventEntity.BreachType.EXCEEDED),
                eq(new BigDecimal("150000000.0000")), eq(new BigDecimal("100000000.0000")),
                eq(BigDecimal.ZERO), eq(new BigDecimal("100000000.0000")), isNull(), any(), eq(NOW)
        );
    }

    @Test
    void consumeReturnsUnavailableWhenUtilizationWasAlreadyReleased() {
        LimitUtilizationEntity released = new LimitUtilizationEntity(
                UUID.randomUUID(), CPTY_ID, DEAL_ID,
                BigDecimal.ZERO, BigDecimal.ZERO,
                LimitUtilizationEntity.UtilizationStatus.RELEASED, NOW
        );
        when(utilizationRepository.findByDealId(DEAL_ID)).thenReturn(Optional.of(released));
        when(utilizationRepository.findByDealIdWithLock(DEAL_ID)).thenReturn(Optional.of(released));
        when(limitRepository.findActiveLimitsWithLock(CPTY_ID, CounterpartyLimitEntity.LimitStatus.ACTIVE))
                .thenReturn(List.of());

        LimitCheckResult result = adapter.consume(DEAL_ID);

        assertThat(result.decision()).isEqualTo(LimitCheckResult.LimitDecision.UNAVAILABLE);
        verify(utilizationRepository, never()).saveAndFlush(any());
    }

    @Test
    void handlesLockTimeoutFailClosedAndLogsIndependentBreach() {
        when(limitRepository.findActiveLimitsWithLock(CPTY_ID, CounterpartyLimitEntity.LimitStatus.ACTIVE))
                .thenThrow(new CannotAcquireLockException("lock timeout"));

        LimitCheckCommand command = new LimitCheckCommand(
                DEAL_ID, CPTY_ID, "FX_SPOT", "VND", new BigDecimal("1000"), LocalDate.of(2026, 12, 19)
        );
        LimitCheckResult result = adapter.checkAndReserve(command);

        assertThat(result.decision()).isEqualTo(LimitCheckResult.LimitDecision.UNAVAILABLE);
        verify(breachEventWriter).recordIndependent(
                eq(CPTY_ID), eq(DEAL_ID), eq(LimitBreachEventEntity.BreachType.UNAVAILABLE),
                isNull(), eq(BigDecimal.ZERO), isNull(), isNull(), isNull(), any(), eq(NOW)
        );
    }
}
