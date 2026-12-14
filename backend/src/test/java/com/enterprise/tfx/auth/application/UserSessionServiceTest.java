package com.enterprise.tfx.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.enterprise.tfx.audit.AuditEventPublisher;
import com.enterprise.tfx.auth.domain.SessionStatus;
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
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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
                auditEventPublisher,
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
                UUID.randomUUID(), "admin01", Set.of("SYSTEM_ADMIN"), Set.of("SESSION_ADMIN"), Set.of(), UUID.randomUUID()
        );
        boolean revokedOwn = userSessionService.revokeSession(sysAdmin, targetSessionId, clientContext);
        assertThat(revokedOwn).isFalse();
        assertThat(session.getStatus()).isEqualTo(SessionStatus.REVOKED);
        assertThat(session.getRevokeReason()).isEqualTo("ADMIN_REVOKE");
        verify(auditEventPublisher).publish(any());
    }
}
