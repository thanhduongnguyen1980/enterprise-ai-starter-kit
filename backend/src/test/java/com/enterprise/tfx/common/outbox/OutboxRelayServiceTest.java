package com.enterprise.tfx.common.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.enterprise.tfx.common.observability.TraceCorrelationFilter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

class OutboxRelayServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-19T08:00:00Z");

    @AfterEach
    void clearMdc() {
        MDC.remove(TraceCorrelationFilter.MDC_TRACE_ID_KEY);
    }

    @Test
    void returnsEmptyResultWithoutCallingPublisherWhenNoPendingEvents() {
        OutboxEventRepository repo = mock(OutboxEventRepository.class);
        OutboxEventPublisher publisher = mock(OutboxEventPublisher.class);
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        OutboxRelayProperties props = OutboxRelayProperties.defaults();
        when(repo.claimPendingBatch(NOW, props.batchSize())).thenReturn(List.of());

        OutboxRelayService service = new OutboxRelayService(
                repo, publisher, props, noOpTxManager(), Clock.fixed(NOW, ZoneOffset.UTC), meterRegistry
        );

        OutboxRelayBatchResult result = service.processNextBatch();

        assertThat(result).isEqualTo(OutboxRelayBatchResult.empty());
        verify(publisher, never()).publish(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void publishesEventMarksPublishedAndRestoresOriginalMdcTraceId() {
        OutboxEventRepository repo = mock(OutboxEventRepository.class);
        OutboxEventPublisher publisher = mock(OutboxEventPublisher.class);
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        OutboxRelayProperties props = OutboxRelayProperties.defaults();
        OutboxEventEntity event = sampleEvent("event-trace-00000000000000000001");
        when(repo.claimPendingBatch(NOW, props.batchSize())).thenReturn(List.of(event));

        AtomicReference<String> observedTraceId = new AtomicReference<>();
        AtomicReference<OutboxEventMessage> publishedMsg = new AtomicReference<>();
        doAnswer(inv -> {
            observedTraceId.set(MDC.get(TraceCorrelationFilter.MDC_TRACE_ID_KEY));
            publishedMsg.set(inv.getArgument(0));
            return null;
        }).when(publisher).publish(org.mockito.ArgumentMatchers.any());

        MDC.put(TraceCorrelationFilter.MDC_TRACE_ID_KEY, "job-trace-0000000000000000000001");
        OutboxRelayService service = new OutboxRelayService(
                repo, publisher, props, noOpTxManager(), Clock.fixed(NOW, ZoneOffset.UTC), meterRegistry
        );

        OutboxRelayBatchResult result = service.processNextBatch();

        assertThat(result).isEqualTo(new OutboxRelayBatchResult(1, 1, 0, 0, 0));
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PUBLISHED);
        assertThat(event.getPublishedAtUtc()).isEqualTo(NOW);
        assertThat(event.getLastError()).isNull();
        assertThat(observedTraceId.get()).isEqualTo("event-trace-00000000000000000001");
        assertThat(MDC.get(TraceCorrelationFilter.MDC_TRACE_ID_KEY)).isEqualTo("job-trace-0000000000000000000001");
        assertThat(publishedMsg.get().outboxId()).isEqualTo(event.getOutboxId());
        assertThat(meterRegistry.counter(OutboxRelayService.METRIC_EVENTS, "outcome", "published").count()).isEqualTo(1.0);
    }

    @Test
    void archivesEventsWithoutCallingPublisherInArchiveMode() {
        OutboxEventRepository repo = mock(OutboxEventRepository.class);
        OutboxEventPublisher publisher = mock(OutboxEventPublisher.class);
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        OutboxRelayProperties props = new OutboxRelayProperties(
                true, OutboxRelayProperties.RelayMode.ARCHIVE,
                Duration.ofSeconds(10), Duration.ofSeconds(30),
                50, 5, Duration.ofSeconds(5), Duration.ofMinutes(15)
        );
        OutboxEventEntity event = sampleEvent("trace-archive-000000000000000001");
        when(repo.claimPendingBatch(NOW, 50)).thenReturn(List.of(event));

        OutboxRelayService service = new OutboxRelayService(
                repo, publisher, props, noOpTxManager(), Clock.fixed(NOW, ZoneOffset.UTC), meterRegistry
        );

        OutboxRelayBatchResult result = service.processNextBatch();

        assertThat(result).isEqualTo(new OutboxRelayBatchResult(1, 0, 1, 0, 0));
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.ARCHIVED_MVP);
        assertThat(event.getUpdatedAtUtc()).isEqualTo(NOW);
        verify(publisher, never()).publish(org.mockito.ArgumentMatchers.any());
        assertThat(meterRegistry.counter(OutboxRelayService.METRIC_EVENTS, "outcome", "archived").count()).isEqualTo(1.0);
    }

    @Test
    void retriesTransientFailureWithExponentialBackoffAndIsolatesSiblingEvent() {
        OutboxEventRepository repo = mock(OutboxEventRepository.class);
        OutboxEventPublisher publisher = mock(OutboxEventPublisher.class);
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        OutboxRelayProperties props = new OutboxRelayProperties(
                true, OutboxRelayProperties.RelayMode.PUBLISH,
                Duration.ofSeconds(10), Duration.ofSeconds(30),
                50, 3, Duration.ofSeconds(5), Duration.ofSeconds(15)
        );

        OutboxEventEntity failing = sampleEvent("trace-fail-000000000000000000001");
        OutboxEventEntity healthy = sampleEvent("trace-ok-00000000000000000000002");
        when(repo.claimPendingBatch(NOW, 50)).thenReturn(List.of(failing, healthy));

        doThrow(new IllegalStateException("secret=must-not-leak"))
                .when(publisher)
                .publish(org.mockito.ArgumentMatchers.argThat(m -> m.outboxId().equals(failing.getOutboxId())));

        OutboxRelayService service = new OutboxRelayService(
                repo, publisher, props, noOpTxManager(), Clock.fixed(NOW, ZoneOffset.UTC), meterRegistry
        );

        OutboxRelayBatchResult result = service.processNextBatch();

        assertThat(result).isEqualTo(new OutboxRelayBatchResult(2, 1, 0, 1, 0));
        assertThat(failing.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(failing.getRetryCount()).isEqualTo(1);
        assertThat(failing.getAvailableAtUtc()).isEqualTo(NOW.plusSeconds(5));
        assertThat(failing.getLastError()).isEqualTo("IllegalStateException");

        assertThat(healthy.getStatus()).isEqualTo(OutboxStatus.PUBLISHED);
        assertThat(meterRegistry.counter(OutboxRelayService.METRIC_EVENTS, "outcome", "retried").count()).isEqualTo(1.0);
        assertThat(meterRegistry.counter(OutboxRelayService.METRIC_EVENTS, "outcome", "published").count()).isEqualTo(1.0);
    }

    @Test
    void movesEventToFailedWhenMaxRetriesReachedAndCapsBackoff() {
        OutboxEventRepository repo = mock(OutboxEventRepository.class);
        OutboxEventPublisher publisher = mock(OutboxEventPublisher.class);
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        OutboxRelayProperties props = new OutboxRelayProperties(
                true, OutboxRelayProperties.RelayMode.PUBLISH,
                Duration.ofSeconds(10), Duration.ofSeconds(30),
                50, 3, Duration.ofSeconds(5), Duration.ofSeconds(12)
        );

        OutboxEventEntity event = sampleEvent("trace-dlq-0000000000000000000001");
        event.markRetryFailed("IllegalStateException", NOW.minusSeconds(1), NOW.minusSeconds(10), false);
        event.markRetryFailed("IllegalStateException", NOW.minusSeconds(1), NOW.minusSeconds(5), false);
        assertThat(event.getRetryCount()).isEqualTo(2);

        when(repo.claimPendingBatch(NOW, 50)).thenReturn(List.of(event));
        doThrow(new RuntimeException("boom")).when(publisher).publish(org.mockito.ArgumentMatchers.any());

        OutboxRelayService service = new OutboxRelayService(
                repo, publisher, props, noOpTxManager(), Clock.fixed(NOW, ZoneOffset.UTC), meterRegistry
        );

        OutboxRelayBatchResult result = service.processNextBatch();

        assertThat(result).isEqualTo(new OutboxRelayBatchResult(1, 0, 0, 0, 1));
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.FAILED);
        assertThat(event.getRetryCount()).isEqualTo(3);
        assertThat(event.getAvailableAtUtc()).isEqualTo(NOW.plusSeconds(12));
        assertThat(event.getLastError()).isEqualTo("RuntimeException");
        assertThat(service.computeBackoff(100)).isEqualTo(Duration.ofSeconds(12));
        assertThat(meterRegistry.counter(OutboxRelayService.METRIC_EVENTS, "outcome", "failed").count()).isEqualTo(1.0);
    }

    private static OutboxEventEntity sampleEvent(String traceId) {
        return new OutboxEventEntity(
                UUID.randomUUID(),
                "FX_DEAL",
                UUID.randomUUID(),
                "FxDealBooked",
                1,
                Map.of("dealRef", "FXS-20261219-000001"),
                traceId,
                NOW.minusSeconds(30)
        );
    }

    private static PlatformTransactionManager noOpTxManager() {
        return new PlatformTransactionManager() {
            @Override
            public TransactionStatus getTransaction(TransactionDefinition definition) {
                return new SimpleTransactionStatus();
            }

            @Override
            public void commit(TransactionStatus status) {
            }

            @Override
            public void rollback(TransactionStatus status) {
            }
        };
    }
}
