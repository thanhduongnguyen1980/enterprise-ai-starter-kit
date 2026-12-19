package com.enterprise.tfx.common.outbox;

public record OutboxRelayBatchResult(
        int claimed,
        int published,
        int archived,
        int retried,
        int failed
) {
    public static OutboxRelayBatchResult empty() {
        return new OutboxRelayBatchResult(0, 0, 0, 0, 0);
    }
}
