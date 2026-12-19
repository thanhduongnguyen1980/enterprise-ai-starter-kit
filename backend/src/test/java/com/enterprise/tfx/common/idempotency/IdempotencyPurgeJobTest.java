package com.enterprise.tfx.common.idempotency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.enterprise.tfx.common.observability.TraceCorrelationFilter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

class IdempotencyPurgeJobTest {

    @AfterEach
    void clearMdc() {
        MDC.remove(TraceCorrelationFilter.MDC_TRACE_ID_KEY);
    }

    @Test
    void purgesMultipleBatchesAndStopsWhenBatchIsPartial() {
        IdempotencyService service = mock(IdempotencyService.class);
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        IdempotencyPurgeProperties props = new IdempotencyPurgeProperties(
                true, Duration.ofMinutes(15), Duration.ofMinutes(1), 100, 5
        );
        when(service.purgeExpiredBatch(100)).thenReturn(100, 100, 35);

        IdempotencyPurgeJob job = new IdempotencyPurgeJob(service, props, meterRegistry);
        job.runPurge();

        verify(service, times(3)).purgeExpiredBatch(100);
        assertThat(meterRegistry.counter(IdempotencyPurgeJob.METRIC_DELETED).count()).isEqualTo(235.0);
        assertThat(meterRegistry.counter(IdempotencyPurgeJob.METRIC_RUNS, "outcome", "success").count()).isEqualTo(1.0);
        assertThat(meterRegistry.counter(IdempotencyPurgeJob.METRIC_RUNS, "outcome", "error").count()).isZero();
        assertThat(MDC.get(TraceCorrelationFilter.MDC_TRACE_ID_KEY)).isNull();
    }

    @Test
    void stopsAtMaxBatchesPerRunWhenTableHasLargeBacklog() {
        IdempotencyService service = mock(IdempotencyService.class);
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        IdempotencyPurgeProperties props = new IdempotencyPurgeProperties(
                true, Duration.ofMinutes(15), Duration.ofMinutes(1), 50, 3
        );
        when(service.purgeExpiredBatch(50)).thenReturn(50);

        IdempotencyPurgeJob job = new IdempotencyPurgeJob(service, props, meterRegistry);
        job.runPurge();

        verify(service, times(3)).purgeExpiredBatch(50);
        assertThat(meterRegistry.counter(IdempotencyPurgeJob.METRIC_DELETED).count()).isEqualTo(150.0);
        assertThat(meterRegistry.counter(IdempotencyPurgeJob.METRIC_RUNS, "outcome", "success").count()).isEqualTo(1.0);
    }

    @Test
    void recordsNoopRunWhenNoExpiredRecordsExist() {
        IdempotencyService service = mock(IdempotencyService.class);
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        IdempotencyPurgeProperties props = IdempotencyPurgeProperties.defaults();
        when(service.purgeExpiredBatch(props.batchSize())).thenReturn(0);

        IdempotencyPurgeJob job = new IdempotencyPurgeJob(service, props, meterRegistry);
        job.runPurge();

        verify(service, times(1)).purgeExpiredBatch(props.batchSize());
        assertThat(meterRegistry.counter(IdempotencyPurgeJob.METRIC_DELETED).count()).isZero();
        assertThat(meterRegistry.counter(IdempotencyPurgeJob.METRIC_RUNS, "outcome", "success").count()).isEqualTo(1.0);
    }

    @Test
    void catchesUnexpectedExceptionRecordsErrorMetricAndClearsMdc() {
        IdempotencyService service = mock(IdempotencyService.class);
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        IdempotencyPurgeProperties props = IdempotencyPurgeProperties.defaults();
        when(service.purgeExpiredBatch(props.batchSize())).thenThrow(new IllegalStateException("db down"));

        IdempotencyPurgeJob job = new IdempotencyPurgeJob(service, props, meterRegistry);
        job.runPurge();

        assertThat(meterRegistry.counter(IdempotencyPurgeJob.METRIC_RUNS, "outcome", "error").count()).isEqualTo(1.0);
        assertThat(meterRegistry.counter(IdempotencyPurgeJob.METRIC_RUNS, "outcome", "success").count()).isZero();
        assertThat(meterRegistry.timer(IdempotencyPurgeJob.METRIC_DURATION, "outcome", "error").count()).isEqualTo(1L);
        assertThat(MDC.get(TraceCorrelationFilter.MDC_TRACE_ID_KEY)).isNull();
    }
}
