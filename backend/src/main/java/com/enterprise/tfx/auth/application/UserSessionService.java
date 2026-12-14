package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.audit.AuditEventPublisher;
import com.enterprise.tfx.audit.AuditEventRecord.AuditOutcome;
import com.enterprise.tfx.auth.domain.RoleAuthorityRegistry;
import com.enterprise.tfx.auth.domain.SessionStatus;
import com.enterprise.tfx.auth.domain.UserEntity;
import com.enterprise.tfx.auth.domain.UserSessionEntity;
import com.enterprise.tfx.auth.infrastructure.UserRepository;
import com.enterprise.tfx.auth.infrastructure.UserSessionRepository;
import com.enterprise.tfx.common.api.ForbiddenScopeException;
import com.enterprise.tfx.common.api.ResourceNotFoundException;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Authenticated profile queries and active-session management with owner / SESSION_ADMIN Anti-IDOR enforcement.
 */
@Service
public class UserSessionService {

    private final UserRepository userRepository;
    private final UserSessionRepository userSessionRepository;
    private final AuditEventPublisher auditEventPublisher;
    private final Clock clock;

    public UserSessionService(
            UserRepository userRepository,
            UserSessionRepository userSessionRepository,
            AuditEventPublisher auditEventPublisher,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.userSessionRepository = userSessionRepository;
        this.auditEventPublisher = auditEventPublisher;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentUserProfile(AuthenticatedUser currentUser) {
        UserEntity user = userRepository.findWithRolesAndDesksByUserId(currentUser.userId())
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user profile not found."));
        return UserProfileResponse.from(user);
    }

    @Transactional(readOnly = true)
    public List<UserSessionResponse> listActiveSessions(AuthenticatedUser currentUser) {
        Instant now = Instant.now(clock);
        return userSessionRepository
                .findByUserIdAndStatusOrderByIssuedAtUtcDesc(currentUser.userId(), SessionStatus.ACTIVE)
                .stream()
                .filter(session -> !session.isExpiredAt(now))
                .map(session -> new UserSessionResponse(
                        session.getSessionId(),
                        session.getStatus().name(),
                        session.getIssuedAtUtc(),
                        session.getExpiresAtUtc(),
                        session.getClientIpMasked(),
                        session.getUserAgentSummary(),
                        session.getSessionId().equals(currentUser.sessionId())
                ))
                .toList();
    }

    @Transactional
    public boolean revokeSession(
            AuthenticatedUser currentUser,
            UUID targetSessionId,
            ClientContext clientContext
    ) {
        Instant now = Instant.now(clock);
        UserSessionEntity session = userSessionRepository.findById(targetSessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Session not found."));

        boolean isOwner = session.getUserId().equals(currentUser.userId());
        boolean isSessionAdmin = currentUser.hasAuthority(RoleAuthorityRegistry.AUTHORITY_SESSION_ADMIN);
        if (!isOwner && !isSessionAdmin) {
            auditEventPublisher.publishIndependent(AuthAuditHelper.build(
                    now,
                    currentUser.userId().toString(),
                    AuthAuditHelper.primaryRole(currentUser),
                    "SESSION_REVOKE_DENIED",
                    "AUTH_SESSION",
                    targetSessionId.toString(),
                    AuditOutcome.DENIED,
                    clientContext,
                    Map.of("reason", "NOT_SESSION_OWNER")
            ));
            throw new ForbiddenScopeException("You are not permitted to revoke another user's session.");
        }

        if (session.getStatus() == SessionStatus.ACTIVE) {
            String reason = isOwner ? "USER_REVOKE" : "ADMIN_REVOKE";
            session.markRevoked(now, reason);
            userSessionRepository.save(session);
        }

        auditEventPublisher.publish(AuthAuditHelper.build(
                now,
                currentUser.userId().toString(),
                AuthAuditHelper.primaryRole(currentUser),
                "SESSION_REVOKED",
                "AUTH_SESSION",
                targetSessionId.toString(),
                AuditOutcome.SUCCESS,
                clientContext,
                Map.of("revokedByAdmin", !isOwner)
        ));
        return targetSessionId.equals(currentUser.sessionId());
    }
}
