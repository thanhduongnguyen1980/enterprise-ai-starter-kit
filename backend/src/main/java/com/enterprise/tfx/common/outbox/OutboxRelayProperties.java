package com.enterprise.tfx.common.outbox;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "tfx.outbox.relay")
public record OutboxRelayProperties(
        boolean enabled,
        RelayMode mode,
        Duration fixedDelay,
        Duration initialDelay,
        int batchSize,
        int maxRetries,
        Duration baseBackoff,
        Duration maxBackoff
) {
    public static final int DEFAULT_BATCH_SIZE = 50;
    public static final int MAX_BATCH_SIZE = 500;
    public static final int DEFAULT_MAX_RETRIES = 5;
    public static final int MAX_RETRIES_LIMIT = 20;

    public enum RelayMode {
        PUBLISH,
        ARCHIVE
    }

    public OutboxRelayProperties {
        mode = mode == null ? RelayMode.PUBLISH : mode;
        fixedDelay = (fixedDelay == null || fixedDelay.isZero() || fixedDelay.isNegative())
                ? Duration.ofSeconds(10)
                : fixedDelay;
        initialDelay = (initialDelay == null || initialDelay.isNegative())
                ? Duration.ofSeconds(30)
                : initialDelay;
        if (batchSize <= 0) {
            batchSize = DEFAULT_BATCH_SIZE;
        } else if (batchSize > MAX_BATCH_SIZE) {
            batchSize = MAX_BATCH_SIZE;
        }
        if (maxRetries <= 0) {
            maxRetries = DEFAULT_MAX_RETRIES;
        } else if (maxRetries > MAX_RETRIES_LIMIT) {
            maxRetries = MAX_RETRIES_LIMIT;
        }
        baseBackoff = (baseBackoff == null || baseBackoff.isZero() || baseBackoff.isNegative())
                ? Duration.ofSeconds(5)
                : baseBackoff;
        maxBackoff = (maxBackoff == null || maxBackoff.isZero() || maxBackoff.isNegative())
                ? Duration.ofMinutes(15)
                : maxBackoff;
        if (maxBackoff.compareTo(baseBackoff) < 0) {
            maxBackoff = baseBackoff;
        }
    }

    public static OutboxRelayProperties defaults() {
        return new OutboxRelayProperties(
                false,
                RelayMode.PUBLISH,
                Duration.ofSeconds(10),
                Duration.ofSeconds(30),
                DEFAULT_BATCH_SIZE,
                DEFAULT_MAX_RETRIES,
                Duration.ofSeconds(5),
                Duration.ofMinutes(15)
        );
    }
}
