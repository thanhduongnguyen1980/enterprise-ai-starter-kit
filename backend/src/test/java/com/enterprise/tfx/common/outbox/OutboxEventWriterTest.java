package com.enterprise.tfx.common.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.enterprise.tfx.common.observability.TraceCorrelationFilter;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.MDC;

class OutboxEventWriterTest {

    private static final Instant NOW = Instant.parse("2026-12-17T03:30:00Z");

    @AfterEach
    void clearMdc() {
        MDC.remove(TraceCorrelationFilter.MDC_TRACE_ID_KEY);
    }

    @Test
    void writesPendingOutboxEventWithTraceIdAndRedactedPayload() {
        OutboxEventRepository repository = mock(OutboxEventRepository.class);
        OutboxEventWriter writer = new OutboxEventWriter(repository, Clock.fixed(NOW, ZoneOffset.UTC));
        UUID dealId = UUID.randomUUID();

        MDC.put(TraceCorrelationFilter.MDC_TRACE_ID_KEY, "4bf92f3577b34da6a3ce929d0e0e4736");
        UUID outboxId = writer.write(OutboxEventPayload.v1(
                "FX_DEAL",
                dealId,
                "FxDealBooked",
                Map.of(
                        "dealId", dealId.toString(),
                        "dealRef", "FXS-20261217-000001",
                        "apiKey", "secret-should-redact"
                )
        ));

        ArgumentCaptor<OutboxEventEntity> captor = ArgumentCaptor.forClass(OutboxEventEntity.class);
        verify(repository).save(captor.capture());

        OutboxEventEntity saved = captor.getValue();
        assertThat(saved.getOutboxId()).isEqualTo(outboxId);
        assertThat(saved.getAggregateType()).isEqualTo("FX_DEAL");
        assertThat(saved.getAggregateId()).isEqualTo(dealId);
        assertThat(saved.getEventType()).isEqualTo("FxDealBooked");
        assertThat(saved.getEventVersion()).isEqualTo(1);
        assertThat(saved.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(saved.getRetryCount()).isZero();
        assertThat(saved.getTraceId()).isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
        assertThat(saved.getOccurredAtUtc()).isEqualTo(NOW);
        assertThat(saved.getPayload()).containsEntry("apiKey", "[REDACTED]");
    }
}
