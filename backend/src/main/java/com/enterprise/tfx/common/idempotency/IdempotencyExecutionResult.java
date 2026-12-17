package com.enterprise.tfx.common.idempotency;

/**
 * Result of executing an idempotent command, indicating whether the response was freshly executed or replayed.
 */
public record IdempotencyExecutionResult<T>(
        int statusCode,
        T body,
        String locationHeader,
        boolean replayed
) {
    public static <T> IdempotencyExecutionResult<T> executed(int statusCode, T body, String locationHeader) {
        return new IdempotencyExecutionResult<>(statusCode, body, locationHeader, false);
    }

    public static <T> IdempotencyExecutionResult<T> replayed(int statusCode, T body, String locationHeader) {
        return new IdempotencyExecutionResult<>(statusCode, body, locationHeader, true);
    }
}
