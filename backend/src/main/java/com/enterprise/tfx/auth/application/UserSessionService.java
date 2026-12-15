package com.enterprise.tfx.auth.application;

import com.enterprise.tfx.audit.AuditEventRecord.AuditOutcome;
import com.enterprise.tfx.auth.domain.PermissionCatalog;
import com.enterprise.tfx.auth.domain.SessionStatus;
import com.enterprise.tfx.auth.domain.UserEntity;
import com.enterprise.tfx.auth.domain.UserNotFoundException;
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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Authenticated profile queries and active-session management with owner / SESSION_REVOKE Anti-IDOR enforcement.
 */
@Service
public class UserSessionService {

    private final UserRepository userRepository;
    private final UserSessionRepository userSessionRepository;
    private final AuthAuditLogger auditLogger;
    private final Clock clock;

    public UserSessionService(
            UserRepository userRepository,
            UserSessionRepository userSessionRepository,
            AuthAuditLogger auditLogger,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.userSessionRepository = userSessionRepository;
        this.auditLogger = auditLogger;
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
                .map(session -> toSessionResponse(session, currentUser.sessionId()))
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
        boolean isSessionAdmin = currentUser.hasAuthority(PermissionCatalog.SESSION_REVOKE);
        if (!isOwner && !isSessionAdmin) {
            auditLogger.publishIndependent(
                    now, currentUser, "SESSION_REVOKE_DENIED", "AUTH_SESSION", targetSessionId.toString(),
                    AuditOutcome.DENIED, clientContext, Map.of("reason", "NOT_SESSION_OWNER")
            );
            throw new ForbiddenScopeException("You are not permitted to revoke another user's session.");
        }

        if (session.getStatus() == SessionStatus.ACTIVE) {
            String reason = isOwner ? "USER_REVOKE" : "ADMIN_REVOKE";
            session.markRevoked(now, reason);
            userSessionRepository.save(session);
        }

        auditLogger.publish(
                now, currentUser, "SESSION_REVOKED", "AUTH_SESSION", targetSessionId.toString(),
                AuditOutcome.SUCCESS, clientContext, Map.of("revokedByAdmin", !isOwner)
        );
        return targetSessionId.equals(currentUser.sessionId());
    }

    @Transactional(readOnly = true)
    public List<UserSessionResponse> listActiveSessionsForUser(AuthenticatedUser currentUser, UUID targetUserId) {
        if (!currentUser.hasAuthority(PermissionCatalog.SESSION_GLOBAL_READ)) {
            throw new AccessDeniedException("SESSION_GLOBAL_READ authority is required to inspect another user's sessions.");
        }
        if (!userRepository.existsById(targetUserId)) {
            throw new UserNotFoundException("User not found: " + targetUserId);
        }
        Instant now = Instant.now(clock);
        return userSessionRepository
                .findByUserIdAndStatusOrderByIssuedAtUtcDesc(targetUserId, SessionStatus.ACTIVE)
                .stream()
                .filter(session -> !session.isExpiredAt(now))
                .map(session -> toSessionResponse(session, currentUser.sessionId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public long countActiveSessions(UUID targetUserId, Instant now) {
        return userSessionRepository.countActiveSessionsByUserId(targetUserId, now);
    }

    @Transactional(readOnly = true)
    public long countActiveSessionsByRoleId(UUID roleId, Instant now) {
        return userSessionRepository.countActiveSessionsByRoleId(roleId, now);
    }

    /**
     * Immediately revokes all active sessions for a user inside the caller's active transaction.
     * Reused by logoutAll, password change, admin lock, admin role/desk change, and admin password reset.
     */
    @Transactional
    public int revokeAllActiveSessions(UUID targetUserId, String reason, Instant now) {
        List<UserSessionEntity> activeSessions =
                userSessionRepository.findByUserIdAndStatusOrderByIssuedAtUtcDesc(targetUserId, SessionStatus.ACTIVE);
        if (activeSessions.isEmpty()) {
            return 0;
        }
        for (UserSessionEntity session : activeSessions) {
            session.markRevoked(now, reason);
        }
        userSessionRepository.saveAll(activeSessions);
        return activeSessions.size();
    }

    /**
     * Atomically bulk-revokes all active sessions for every user holding the given roleId (ADR-0007).
     */
    @Transactional
    public int revokeAllActiveSessionsByRoleId(UUID roleId, String reason, Instant now) {
        return userSessionRepository.revokeActiveSessionsByRoleId(roleId, reason, now);
    }

    private UserSessionResponse toSessionResponse(UserSessionEntity session, UUID currentSessionId) {
        return new UserSessionResponse(
                session.getSessionId(),
                session.getStatus().name(),
                session.getIssuedAtUtc(),
                session.getExpiresAtUtc(),
                session.getClientIpMasked(),
                session.getUserAgentSummary(),
                session.getSessionId().equals(currentSessionId)
        );
    }
}
