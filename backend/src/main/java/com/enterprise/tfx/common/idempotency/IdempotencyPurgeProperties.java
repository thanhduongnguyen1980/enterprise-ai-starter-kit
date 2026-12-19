package com.enterprise.tfx.common.idempotency;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "tfx.idempotency.purge")
public record IdempotencyPurgeProperties(
        boolean enabled,
        Duration fixedDelay,
        Duration initialDelay,
        int batchSize,
        int maxBatchesPerRun
) {
    public static final int DEFAULT_BATCH_SIZE = 500;
    public static final int MAX_BATCH_SIZE = 5000;
    public static final int DEFAULT_MAX_BATCHES_PER_RUN = 20;
    public static final int MAX_BATCHES_LIMIT = 100;

    public IdempotencyPurgeProperties {
        fixedDelay = (fixedDelay == null || fixedDelay.isZero() || fixedDelay.isNegative())
                ? Duration.ofMinutes(15)
                : fixedDelay;
        initialDelay = (initialDelay == null || initialDelay.isNegative())
                ? Duration.ofMinutes(1)
                : initialDelay;
        if (batchSize <= 0) {
            batchSize = DEFAULT_BATCH_SIZE;
        } else if (batchSize > MAX_BATCH_SIZE) {
            batchSize = MAX_BATCH_SIZE;
        }
        if (maxBatchesPerRun <= 0) {
            maxBatchesPerRun = DEFAULT_MAX_BATCHES_PER_RUN;
        } else if (maxBatchesPerRun > MAX_BATCHES_LIMIT) {
            maxBatchesPerRun = MAX_BATCHES_LIMIT;
        }
    }

    public static IdempotencyPurgeProperties defaults() {
        return new IdempotencyPurgeProperties(
                true,
                Duration.ofMinutes(15),
                Duration.ofMinutes(1),
                DEFAULT_BATCH_SIZE,
                DEFAULT_MAX_BATCHES_PER_RUN
        );
    }
}
