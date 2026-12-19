package com.enterprise.tfx.common.idempotency;

import com.enterprise.tfx.common.observability.TraceCorrelationFilter;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled cleanup job for expired {@code idempotency_records} (ADR-0005).
 * Deletes expired rows in bounded, independent transactions to avoid long row locks
 * and I/O spikes on pooled PostgreSQL connections.
 */
@Component
@ConditionalOnProperty(
        prefix = "tfx.idempotency.purge",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class IdempotencyPurgeJob {

    public static final String METRIC_DELETED = "tfx.idempotency.purge.deleted";
    public static final String METRIC_RUNS = "tfx.idempotency.purge.runs";
    public static final String METRIC_DURATION = "tfx.idempotency.purge.duration";

    private static final Logger log = LoggerFactory.getLogger(IdempotencyPurgeJob.class);

    private final IdempotencyService idempotencyService;
    private final IdempotencyPurgeProperties properties;
    private final Counter deletedCounter;
    private final Counter successRunsCounter;
    private final Counter errorRunsCounter;
    private final Timer successDurationTimer;
    private final Timer errorDurationTimer;

    public IdempotencyPurgeJob(
            IdempotencyService idempotencyService,
            IdempotencyPurgeProperties properties,
            MeterRegistry meterRegistry
    ) {
        this.idempotencyService = idempotencyService;
        this.properties = properties;
        this.deletedCounter = Counter.builder(METRIC_DELETED)
                .description("Total expired idempotency records deleted by scheduled purge")
                .register(meterRegistry);
        this.successRunsCounter = Counter.builder(METRIC_RUNS)
                .tag("outcome", "success")
                .description("Scheduled idempotency purge executions")
                .register(meterRegistry);
        this.errorRunsCounter = Counter.builder(METRIC_RUNS)
                .tag("outcome", "error")
                .description("Scheduled idempotency purge executions")
                .register(meterRegistry);
        this.successDurationTimer = Timer.builder(METRIC_DURATION)
                .tag("outcome", "success")
                .description("Duration of scheduled idempotency purge runs")
                .register(meterRegistry);
        this.errorDurationTimer = Timer.builder(METRIC_DURATION)
                .tag("outcome", "error")
                .description("Duration of scheduled idempotency purge runs")
                .register(meterRegistry);
    }

    @Scheduled(
            fixedDelayString = "${tfx.idempotency.purge.fixed-delay:PT15M}",
            initialDelayString = "${tfx.idempotency.purge.initial-delay:PT1M}"
    )
    public void runPurge() {
        boolean putTraceId = false;
        String traceId = MDC.get(TraceCorrelationFilter.MDC_TRACE_ID_KEY);
        if (traceId == null || traceId.isBlank()) {
            traceId = UUID.randomUUID().toString().replace("-", "");
            MDC.put(TraceCorrelationFilter.MDC_TRACE_ID_KEY, traceId);
            putTraceId = true;
        }

        long startNanos = System.nanoTime();
        int totalDeleted = 0;
        int batchesExecuted = 0;
        try {
            int batchSize = properties.batchSize();
            int maxBatches = properties.maxBatchesPerRun();
            for (int i = 0; i < maxBatches; i++) {
                int deleted = idempotencyService.purgeExpiredBatch(batchSize);
                batchesExecuted++;
                totalDeleted += deleted;
                if (deleted < batchSize) {
                    break;
                }
            }

            if (totalDeleted > 0) {
                deletedCounter.increment(totalDeleted);
                log.info(
                        "idempotencyPurgeCompleted deleted={} batches={} traceId={}",
                        totalDeleted,
                        batchesExecuted,
                        traceId
                );
            } else {
                log.debug("idempotencyPurgeNoop batches={} traceId={}", batchesExecuted, traceId);
            }
            successRunsCounter.increment();
            successDurationTimer.record(System.nanoTime() - startNanos, TimeUnit.NANOSECONDS);
        } catch (RuntimeException ex) {
            errorRunsCounter.increment();
            errorDurationTimer.record(System.nanoTime() - startNanos, TimeUnit.NANOSECONDS);
            log.error(
                    "idempotencyPurgeFailed errorType={} deletedBeforeError={} batches={} traceId={}",
                    ex.getClass().getSimpleName(),
                    totalDeleted,
                    batchesExecuted,
                    traceId,
                    ex
            );
        } finally {
            if (putTraceId) {
                MDC.remove(TraceCorrelationFilter.MDC_TRACE_ID_KEY);
            }
        }
    }
}
