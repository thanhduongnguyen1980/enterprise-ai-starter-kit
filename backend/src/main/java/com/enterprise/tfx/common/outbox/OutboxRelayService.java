package com.enterprise.tfx.common.outbox;

import com.enterprise.tfx.common.observability.TraceCorrelationFilter;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Claims and processes ready {@code outbox_events} rows inside a short PostgreSQL
 * {@code FOR UPDATE SKIP LOCKED} transaction (ADR-0005).
 *
 * <p>Wave 3A uses a single short transaction per batch while publishers are in-process/logging
 * adapters. When integrating a remote HTTP/broker publisher, introduce a two-phase lease
 * column/status in a forward-only Flyway migration so DB locks are never held across remote I/O.
 */
@Service
public class OutboxRelayService {

    public static final String METRIC_EVENTS = "tfx.outbox.relay.events";

    private static final Logger log = LoggerFactory.getLogger(OutboxRelayService.class);

    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventPublisher outboxEventPublisher;
    private final OutboxRelayProperties properties;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;
    private final Counter publishedCounter;
    private final Counter archivedCounter;
    private final Counter retriedCounter;
    private final Counter failedCounter;

    public OutboxRelayService(
            OutboxEventRepository outboxEventRepository,
            OutboxEventPublisher outboxEventPublisher,
            OutboxRelayProperties properties,
            PlatformTransactionManager transactionManager,
            Clock clock,
            MeterRegistry meterRegistry
    ) {
        this.outboxEventRepository = outboxEventRepository;
        this.outboxEventPublisher = outboxEventPublisher;
        this.properties = properties;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.clock = clock;
        this.publishedCounter = Counter.builder(METRIC_EVENTS)
                .tag("outcome", "published")
                .description("Outbox events processed by relay worker")
                .register(meterRegistry);
        this.archivedCounter = Counter.builder(METRIC_EVENTS)
                .tag("outcome", "archived")
                .description("Outbox events processed by relay worker")
                .register(meterRegistry);
        this.retriedCounter = Counter.builder(METRIC_EVENTS)
                .tag("outcome", "retried")
                .description("Outbox events processed by relay worker")
                .register(meterRegistry);
        this.failedCounter = Counter.builder(METRIC_EVENTS)
                .tag("outcome", "failed")
                .description("Outbox events processed by relay worker")
                .register(meterRegistry);
    }

    public OutboxRelayBatchResult processNextBatch() {
        OutboxRelayBatchResult result = transactionTemplate.execute(status -> executeBatch());
        return result == null ? OutboxRelayBatchResult.empty() : result;
    }

    private OutboxRelayBatchResult executeBatch() {
        Instant now = clock.instant();
        List<OutboxEventEntity> batch = outboxEventRepository.claimPendingBatch(now, properties.batchSize());
        if (batch.isEmpty()) {
            return OutboxRelayBatchResult.empty();
        }

        int published = 0;
        int archived = 0;
        int retried = 0;
        int failed = 0;

        for (OutboxEventEntity event : batch) {
            String previousTraceId = MDC.get(TraceCorrelationFilter.MDC_TRACE_ID_KEY);
            boolean restoredTraceId = false;
            String eventTraceId = event.getTraceId();
            if (eventTraceId != null && !eventTraceId.isBlank()) {
                MDC.put(TraceCorrelationFilter.MDC_TRACE_ID_KEY, eventTraceId);
                restoredTraceId = true;
            }
            try {
                if (properties.mode() == OutboxRelayProperties.RelayMode.ARCHIVE) {
                    event.markArchived(now);
                    archived++;
                    archivedCounter.increment();
                } else {
                    outboxEventPublisher.publish(OutboxEventMessage.from(event));
                    event.markPublished(now);
                    published++;
                    publishedCounter.increment();
                }
            } catch (RuntimeException ex) {
                int priorRetries = event.getRetryCount();
                boolean terminal = (priorRetries + 1) >= properties.maxRetries();
                Duration backoff = computeBackoff(priorRetries);
                Instant nextAvailableAt = now.plus(backoff);
                String errorSummary = summarizeError(ex);
                event.markRetryFailed(errorSummary, nextAvailableAt, now, terminal);
                if (terminal) {
                    failed++;
                    failedCounter.increment();
                    log.error(
                            "outboxEventMovedToDeadLetter outboxId={} eventType={} retryCount={} errorType={} traceId={}",
                            event.getOutboxId(),
                            event.getEventType(),
                            event.getRetryCount(),
                            errorSummary,
                            eventTraceId
                    );
                } else {
                    retried++;
                    retriedCounter.increment();
                    log.warn(
                            "outboxEventPublishFailed outboxId={} eventType={} retryCount={} nextAvailableAtUtc={} errorType={} traceId={}",
                            event.getOutboxId(),
                            event.getEventType(),
                            event.getRetryCount(),
                            nextAvailableAt,
                            errorSummary,
                            eventTraceId
                    );
                }
            } finally {
                if (restoredTraceId) {
                    if (previousTraceId == null) {
                        MDC.remove(TraceCorrelationFilter.MDC_TRACE_ID_KEY);
                    } else {
                        MDC.put(TraceCorrelationFilter.MDC_TRACE_ID_KEY, previousTraceId);
                    }
                }
            }
        }

        return new OutboxRelayBatchResult(batch.size(), published, archived, retried, failed);
    }

    Duration computeBackoff(int priorRetryCount) {
        Duration base = properties.baseBackoff();
        Duration max = properties.maxBackoff();
        if (priorRetryCount <= 0) {
            return base.compareTo(max) > 0 ? max : base;
        }
        Duration result = base;
        for (int i = 0; i < priorRetryCount; i++) {
            if (result.compareTo(max) >= 0) {
                return max;
            }
            try {
                result = result.multipliedBy(2);
            } catch (ArithmeticException overflow) {
                return max;
            }
        }
        return result.compareTo(max) > 0 ? max : result;
    }

    private static String summarizeError(RuntimeException ex) {
        String simpleName = ex.getClass().getSimpleName();
        return simpleName.isBlank() ? "RuntimeException" : simpleName;
    }
}
