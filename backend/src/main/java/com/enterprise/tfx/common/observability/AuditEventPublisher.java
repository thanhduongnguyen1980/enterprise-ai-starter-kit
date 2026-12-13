package com.enterprise.tfx.common.observability;

public interface AuditEventPublisher {

    void publish(AuditEventRecord event);
}
