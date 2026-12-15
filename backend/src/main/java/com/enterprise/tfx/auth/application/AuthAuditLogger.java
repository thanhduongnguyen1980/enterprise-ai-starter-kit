package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.audit.AuditEventPublisher;
import com.enterprise.tfx.audit.AuditEventRecord.AuditOutcome;
import com.enterprise.tfx.auth.domain.UserEntity;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import java.time.Instant;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Facade over {@link AuditEventPublisher} and {@link AuthAuditHelper} to keep auth/user audit
 * emission concise and consistent across transactional and independent-audit flows.
 */
@Component
public class AuthAuditLogger {

    private final AuditEventPublisher auditEventPublisher;

    public AuthAuditLogger(AuditEventPublisher auditEventPublisher) {
        this.auditEventPublisher = auditEventPublisher;
    }

    public void publish(
            Instant occurredAt,
            String actorId,
            String actorRole,
            String action,
            String resourceType,
            String resourceId,
            AuditOutcome outcome,
            ClientContext clientContext,
            Map<String, Object> metadata
    ) {
        auditEventPublisher.publish(AuthAuditHelper.build(
                occurredAt, actorId, actorRole, action, resourceType, resourceId, outcome, clientContext, metadata
        ));
    }

    public void publishIndependent(
            Instant occurredAt,
            String actorId,
            String actorRole,
            String action,
            String resourceType,
            String resourceId,
            AuditOutcome outcome,
            ClientContext clientContext,
            Map<String, Object> metadata
    ) {
        auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                occurredAt, actorId, actorRole, action, resourceType, resourceId, outcome, clientContext, metadata
        ));
    }

    public void publish(
            Instant occurredAt,
            AuthenticatedUser actor,
            String action,
            String resourceType,
            String resourceId,
            AuditOutcome outcome,
            ClientContext clientContext,
            Map<String, Object> metadata
    ) {
        publish(
                occurredAt,
                actor.userId().toString(),
                AuthAuditHelper.primaryRole(actor),
                action,
                resourceType,
                resourceId,
                outcome,
                clientContext,
                metadata
        );
    }

    public void publishIndependent(
            Instant occurredAt,
            AuthenticatedUser actor,
            String action,
            String resourceType,
            String resourceId,
            AuditOutcome outcome,
            ClientContext clientContext,
            Map<String, Object> metadata
    ) {
        publishIndependent(
                occurredAt,
                actor.userId().toString(),
                AuthAuditHelper.primaryRole(actor),
                action,
                resourceType,
                resourceId,
                outcome,
                clientContext,
                metadata
        );
    }

    public void publish(
            Instant occurredAt,
            UserEntity actor,
            String action,
            String resourceType,
            String resourceId,
            AuditOutcome outcome,
            ClientContext clientContext,
            Map<String, Object> metadata
    ) {
        publish(
                occurredAt,
                actor.getUserId().toString(),
                actor.primaryRoleOrDefault(),
                action,
                resourceType,
                resourceId,
                outcome,
                clientContext,
                metadata
        );
    }

    public void publishIndependent(
            Instant occurredAt,
            UserEntity actor,
            String action,
            String resourceType,
            String resourceId,
            AuditOutcome outcome,
            ClientContext clientContext,
            Map<String, Object> metadata
    ) {
        publishIndependent(
                occurredAt,
                actor.getUserId().toString(),
                actor.primaryRoleOrDefault(),
                action,
                resourceType,
                resourceId,
                outcome,
                clientContext,
                metadata
        );
    }
}
