package com.enterprise.tfx.common.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.enterprise.tfx.common.observability.TraceCorrelationFilter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

class OutboxRelayJobTest {

    @AfterEach
    void clearMdc() {
        MDC.remove(TraceCorrelationFilter.MDC_TRACE_ID_KEY);
    }

    @Test
    void delegatesToServiceRecordsSuccessMetricsAndClearsMdc() {
        OutboxRelayService service = mock(OutboxRelayService.class);
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        when(service.processNextBatch()).thenReturn(new OutboxRelayBatchResult(2, 2, 0, 0, 0));

        OutboxRelayJob job = new OutboxRelayJob(service, meterRegistry);
        job.runRelay();

        verify(service).processNextBatch();
        assertThat(meterRegistry.counter(OutboxRelayJob.METRIC_RUNS, "outcome", "success").count()).isEqualTo(1.0);
        assertThat(meterRegistry.counter(OutboxRelayJob.METRIC_RUNS, "outcome", "error").count()).isZero();
        assertThat(meterRegistry.timer(OutboxRelayJob.METRIC_DURATION, "outcome", "success").count()).isEqualTo(1L);
        assertThat(MDC.get(TraceCorrelationFilter.MDC_TRACE_ID_KEY)).isNull();
    }

    @Test
    void catchesUnexpectedExceptionRecordsErrorMetricAndClearsMdc() {
        OutboxRelayService service = mock(OutboxRelayService.class);
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        when(service.processNextBatch()).thenThrow(new IllegalStateException("db unavailable"));

        OutboxRelayJob job = new OutboxRelayJob(service, meterRegistry);
        job.runRelay();

        assertThat(meterRegistry.counter(OutboxRelayJob.METRIC_RUNS, "outcome", "error").count()).isEqualTo(1.0);
        assertThat(meterRegistry.counter(OutboxRelayJob.METRIC_RUNS, "outcome", "success").count()).isZero();
        assertThat(meterRegistry.timer(OutboxRelayJob.METRIC_DURATION, "outcome", "error").count()).isEqualTo(1L);
        assertThat(MDC.get(TraceCorrelationFilter.MDC_TRACE_ID_KEY)).isNull();
    }
}
