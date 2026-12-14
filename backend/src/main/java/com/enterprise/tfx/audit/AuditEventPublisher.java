package com.enterprise.tfx.audit;

/**
 * Public cross-module boundary for the append-only compliance audit trail.
 */
public interface AuditEventPublisher {

    /**
     * Persists an audit event inside the caller's active ACID transaction (default for domain state mutations).
     */
    void publish(AuditEventRecord event);

    /**
     * Persists an audit event in an independent transaction ({@code REQUIRES_NEW}) for security failures
     * or denials whose caller throws an exception and must still leave an immutable audit record.
     */
    void publishIndependent(AuditEventRecord event);
}
