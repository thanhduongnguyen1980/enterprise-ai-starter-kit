package com.enterprise.tfx.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.enterprise.tfx.audit.AuditEventPublisher;
import com.enterprise.tfx.auth.domain.SessionStatus;
import com.enterprise.tfx.auth.domain.UserNotFoundException;
import com.enterprise.tfx.auth.domain.UserSessionEntity;
import com.enterprise.tfx.auth.infrastructure.OpaqueTokenGenerator;
import com.enterprise.tfx.auth.infrastructure.UserRepository;
import com.enterprise.tfx.auth.infrastructure.UserSessionRepository;
import com.enterprise.tfx.common.api.ForbiddenScopeException;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

class UserSessionServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-14T08:00:00Z");

    private UserRepository userRepository;
    private UserSessionRepository userSessionRepository;
    private AuditEventPublisher auditEventPublisher;
    private UserSessionService userSessionService;
    private final OpaqueTokenGenerator opaqueTokenGenerator = new OpaqueTokenGenerator();
    private final ClientContext clientContext = new ClientContext("10.0.x.x", "Vitest-Client/1.0", "trace-session-01");

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        userSessionRepository = mock(UserSessionRepository.class);
        auditEventPublisher = mock(AuditEventPublisher.class);
        userSessionService = new UserSessionService(
                userRepository,
                userSessionRepository,
                new AuthAuditLogger(auditEventPublisher),
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void revokeSessionEnforcesOwnerOrSessionAdminAntiIdor() {
        UUID ownerId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();
        UUID targetSessionId = UUID.randomUUID();
        UserSessionEntity session = new UserSessionEntity(
                targetSessionId,
                UUID.randomUUID(),
                ownerId,
                opaqueTokenGenerator.sha256Hex("sample"),
                FIXED_NOW,
                FIXED_NOW.plus(Duration.ofHours(8)),
                "10.0.x.x",
                "Browser"
        );
        when(userSessionRepository.findById(targetSessionId)).thenReturn(Optional.of(session));

        AuthenticatedUser otherTrader = new AuthenticatedUser(
                otherUserId, "trader_hn01", Set.of("FO_TRADER"), Set.of("FX_DEAL_READ"), Set.of(), UUID.randomUUID()
        );
        assertThatThrownBy(() -> userSessionService.revokeSession(otherTrader, targetSessionId, clientContext))
                .isInstanceOf(ForbiddenScopeException.class);
        assertThat(session.getStatus()).isEqualTo(SessionStatus.ACTIVE);
        verify(auditEventPublisher).publishIndependent(any());

        AuthenticatedUser sysAdmin = new AuthenticatedUser(
                UUID.randomUUID(), "admin01", Set.of("SYSTEM_ADMIN"), Set.of("SESSION_REVOKE"), Set.of(), UUID.randomUUID()
        );
        boolean revokedOwn = userSessionService.revokeSession(sysAdmin, targetSessionId, clientContext);
        assertThat(revokedOwn).isFalse();
        assertThat(session.getStatus()).isEqualTo(SessionStatus.REVOKED);
        assertThat(session.getRevokeReason()).isEqualTo("ADMIN_REVOKE");
        verify(auditEventPublisher).publish(any());
    }

    @Test
    void revokeAllActiveSessionsAndListActiveSessionsForUserEnforceAuthorityAndExistence() {
        UUID targetUserId = UUID.randomUUID();
        UserSessionEntity active = new UserSessionEntity(
                UUID.randomUUID(),
                UUID.randomUUID(),
                targetUserId,
                opaqueTokenGenerator.sha256Hex("s1"),
                FIXED_NOW,
                FIXED_NOW.plus(Duration.ofHours(8)),
                "10.0.x.x",
                "Chrome"
        );
        when(userSessionRepository.findByUserIdAndStatusOrderByIssuedAtUtcDesc(targetUserId, SessionStatus.ACTIVE))
                .thenReturn(List.of(active));

        AuthenticatedUser trader = new AuthenticatedUser(
                UUID.randomUUID(), "trader_hcm01", Set.of("FO_TRADER"), Set.of("FX_DEAL_READ"), Set.of(), UUID.randomUUID()
        );
        assertThatThrownBy(() -> userSessionService.listActiveSessionsForUser(trader, targetUserId))
                .isInstanceOf(AccessDeniedException.class);

        AuthenticatedUser auditor = new AuthenticatedUser(
                UUID.randomUUID(), "auditor01", Set.of("AUDITOR"), Set.of("USER_READ", "SESSION_GLOBAL_READ"), Set.of(), UUID.randomUUID()
        );
        when(userRepository.existsById(targetUserId)).thenReturn(false);
        assertThatThrownBy(() -> userSessionService.listActiveSessionsForUser(auditor, targetUserId))
                .isInstanceOf(UserNotFoundException.class);

        when(userRepository.existsById(targetUserId)).thenReturn(true);
        List<UserSessionResponse> sessions = userSessionService.listActiveSessionsForUser(auditor, targetUserId);
        assertThat(sessions).hasSize(1);
        assertThat(sessions.get(0).sessionId()).isEqualTo(active.getSessionId());

        int revoked = userSessionService.revokeAllActiveSessions(targetUserId, "ADMIN_USER_LOCKED", FIXED_NOW);
        assertThat(revoked).isEqualTo(1);
        assertThat(active.getStatus()).isEqualTo(SessionStatus.REVOKED);
        assertThat(active.getRevokeReason()).isEqualTo("ADMIN_USER_LOCKED");
    }
}
