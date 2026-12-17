package com.enterprise.tfx.common.idempotency;

/**
 * Outcome returned by a business command supplier executed under {@link IdempotencyService}.
 */
public record IdempotencyActionOutcome<T>(
        int statusCode,
        T body,
        String locationHeader
) {
    public static <T> IdempotencyActionOutcome<T> ok(T body) {
        return new IdempotencyActionOutcome<>(200, body, null);
    }

    public static <T> IdempotencyActionOutcome<T> created(T body, String locationHeader) {
        return new IdempotencyActionOutcome<>(201, body, locationHeader);
    }
}
