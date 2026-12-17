package com.enterprise.tfx.common.outbox;

public enum OutboxStatus {
    PENDING,
    PUBLISHED,
    FAILED,
    ARCHIVED_MVP
}
