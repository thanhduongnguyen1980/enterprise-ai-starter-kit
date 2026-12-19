package com.enterprise.tfx.common.outbox;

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
 * Scheduled poller invoking {@link OutboxRelayService#processNextBatch()}.
 * Disabled by default ({@code tfx.outbox.relay.enabled=false}) per ADR-0005 until
 * a downstream consumer or broker is active.
 */
@Component
@ConditionalOnProperty(
        prefix = "tfx.outbox.relay",
        name = "enabled",
        havingValue = "true"
)
public class OutboxRelayJob {

    public static final String METRIC_RUNS = "tfx.outbox.relay.runs";
    public static final String METRIC_DURATION = "tfx.outbox.relay.duration";

    private static final Logger log = LoggerFactory.getLogger(OutboxRelayJob.class);

    private final OutboxRelayService outboxRelayService;
    private final Counter successRunsCounter;
    private final Counter errorRunsCounter;
    private final Timer successDurationTimer;
    private final Timer errorDurationTimer;

    public OutboxRelayJob(OutboxRelayService outboxRelayService, MeterRegistry meterRegistry) {
        this.outboxRelayService = outboxRelayService;
        this.successRunsCounter = Counter.builder(METRIC_RUNS)
                .tag("outcome", "success")
                .description("Scheduled outbox relay polling executions")
                .register(meterRegistry);
        this.errorRunsCounter = Counter.builder(METRIC_RUNS)
                .tag("outcome", "error")
                .description("Scheduled outbox relay polling executions")
                .register(meterRegistry);
        this.successDurationTimer = Timer.builder(METRIC_DURATION)
                .tag("outcome", "success")
                .description("Duration of scheduled outbox relay polling runs")
                .register(meterRegistry);
        this.errorDurationTimer = Timer.builder(METRIC_DURATION)
                .tag("outcome", "error")
                .description("Duration of scheduled outbox relay polling runs")
                .register(meterRegistry);
    }

    @Scheduled(
            fixedDelayString = "${tfx.outbox.relay.fixed-delay:PT10S}",
            initialDelayString = "${tfx.outbox.relay.initial-delay:PT30S}"
    )
    public void runRelay() {
        boolean putTraceId = false;
        String traceId = MDC.get(TraceCorrelationFilter.MDC_TRACE_ID_KEY);
        if (traceId == null || traceId.isBlank()) {
            traceId = UUID.randomUUID().toString().replace("-", "");
            MDC.put(TraceCorrelationFilter.MDC_TRACE_ID_KEY, traceId);
            putTraceId = true;
        }

        long startNanos = System.nanoTime();
        try {
            OutboxRelayBatchResult result = outboxRelayService.processNextBatch();
            if (result.claimed() > 0) {
                log.info(
                        "outboxRelayBatchCompleted claimed={} published={} archived={} retried={} failed={} traceId={}",
                        result.claimed(),
                        result.published(),
                        result.archived(),
                        result.retried(),
                        result.failed(),
                        traceId
                );
            } else {
                log.debug("outboxRelayBatchEmpty traceId={}", traceId);
            }
            successRunsCounter.increment();
            successDurationTimer.record(System.nanoTime() - startNanos, TimeUnit.NANOSECONDS);
        } catch (RuntimeException ex) {
            errorRunsCounter.increment();
            errorDurationTimer.record(System.nanoTime() - startNanos, TimeUnit.NANOSECONDS);
            log.error(
                    "outboxRelayRunFailed errorType={} traceId={}",
                    ex.getClass().getSimpleName(),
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
