package com.enterprise.tfx.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.enterprise.tfx.auth.domain.AccountLockedException;
import com.enterprise.tfx.auth.domain.DeskEntity;
import com.enterprise.tfx.auth.domain.InvalidCredentialsException;
import com.enterprise.tfx.auth.domain.InvalidTokenException;
import com.enterprise.tfx.auth.domain.RoleEntity;
import com.enterprise.tfx.auth.domain.SessionStatus;
import com.enterprise.tfx.auth.domain.TokenReuseDetectedException;
import com.enterprise.tfx.auth.domain.UserEntity;
import com.enterprise.tfx.auth.domain.UserSessionEntity;
import com.enterprise.tfx.auth.domain.UserStatus;
import com.enterprise.tfx.auth.infrastructure.AuthProperties;
import com.enterprise.tfx.auth.infrastructure.JwtTokenService;
import com.enterprise.tfx.auth.infrastructure.OpaqueTokenGenerator;
import com.enterprise.tfx.auth.infrastructure.UserRepository;
import com.enterprise.tfx.auth.infrastructure.UserSessionRepository;
import com.enterprise.tfx.common.api.ForbiddenScopeException;
import com.enterprise.tfx.common.observability.AuditEventPublisher;
import com.enterprise.tfx.common.observability.AuditEventRecord;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-14T08:00:00Z");
    private static final String SYNTHETIC_PASSWORD = "Synthetic#2026Login!";

    private UserRepository userRepository;
    private UserSessionRepository userSessionRepository;
    private PasswordEncoder passwordEncoder;
    private JwtTokenService jwtTokenService;
    private OpaqueTokenGenerator opaqueTokenGenerator;
    private AuditEventPublisher auditEventPublisher;
    private AuthProperties authProperties;
    private AuthService authService;

    private final ClientContext clientContext = new ClientContext("10.0.x.x", "Vitest-Client/1.0", "trace-auth-01");

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        userSessionRepository = mock(UserSessionRepository.class);
        // Cost 4 in unit test keeps BCrypt verification fast while exercising real BCrypt matching.
        passwordEncoder = new BCryptPasswordEncoder(4);
        authProperties = AuthProperties.defaults();
        Clock fixedClock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        jwtTokenService = new JwtTokenService(authProperties, new ObjectMapper(), fixedClock);
        opaqueTokenGenerator = new OpaqueTokenGenerator();
        auditEventPublisher = mock(AuditEventPublisher.class);
        authService = new AuthService(
                userRepository,
                userSessionRepository,
                passwordEncoder,
                jwtTokenService,
                opaqueTokenGenerator,
                auditEventPublisher,
                authProperties,
                fixedClock
        );
    }

    @Test
    void loginSuccessIssuesRs256AccessJwtStoresHashedRefreshTokenAndAuditsWithoutSecrets() {
        UserEntity user = createSyntheticTrader();
        when(userRepository.findByUsernameIgnoreCase("trader_hcm01")).thenReturn(Optional.of(user));

        AuthTokenResult result = authService.login("Trader_HCM01", SYNTHETIC_PASSWORD, clientContext);

        assertThat(result.accessToken()).isNotBlank();
        assertThat(result.expiresInSeconds()).isEqualTo(900L);
        assertThat(result.rawRefreshToken()).isNotBlank();
        assertThat(result.user().username()).isEqualTo("trader_hcm01");
        assertThat(result.user().roles()).containsExactly("FO_TRADER");
        assertThat(result.user().authorities()).contains("FX_DEAL_CREATE", "FX_DEAL_READ");
        assertThat(result.user().desks()).hasSize(1);

        ArgumentCaptor<UserSessionEntity> sessionCaptor = ArgumentCaptor.forClass(UserSessionEntity.class);
        verify(userSessionRepository).save(sessionCaptor.capture());
        UserSessionEntity savedSession = sessionCaptor.getValue();
        assertThat(savedSession.getStatus()).isEqualTo(SessionStatus.ACTIVE);
        assertThat(savedSession.getRefreshTokenHash())
                .isEqualTo(opaqueTokenGenerator.sha256Hex(result.rawRefreshToken()))
                .isNotEqualTo(result.rawRefreshToken());

        AuthenticatedUser verifiedPrincipal = jwtTokenService.verifyAccessToken(result.accessToken());
        assertThat(verifiedPrincipal.userId()).isEqualTo(user.getUserId());
        assertThat(verifiedPrincipal.sessionId()).isEqualTo(savedSession.getSessionId());

        ArgumentCaptor<AuditEventRecord> auditCaptor = ArgumentCaptor.forClass(AuditEventRecord.class);
        verify(auditEventPublisher).publish(auditCaptor.capture());
        AuditEventRecord audit = auditCaptor.getValue();
        assertThat(audit.action()).isEqualTo("LOGIN_SUCCESS");
        assertThat(audit.outcome()).isEqualTo(AuditEventRecord.AuditOutcome.SUCCESS);
        assertThat(audit.traceId()).isEqualTo("trace-auth-01");
        assertThat(audit.redactedDiff().toString())
                .doesNotContain(SYNTHETIC_PASSWORD)
                .doesNotContain(result.rawRefreshToken())
                .doesNotContain(result.accessToken());
    }

    @Test
    void fiveConsecutiveFailedLoginsLockAccountForFifteenMinutesAndRejectSixthAttempt() {
        UserEntity user = createSyntheticTrader();
        when(userRepository.findByUsernameIgnoreCase("trader_hcm01")).thenReturn(Optional.of(user));

        for (int attempt = 1; attempt <= 4; attempt++) {
            assertThatThrownBy(() -> authService.login("trader_hcm01", "WrongPassword#1", clientContext))
                    .isInstanceOf(InvalidCredentialsException.class);
        }
        assertThat(user.getFailedLoginAttempts()).isEqualTo(4);
        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);

        // 5th attempt triggers 15-minute lockout (423 Locked)
        assertThatThrownBy(() -> authService.login("trader_hcm01", "WrongPassword#1", clientContext))
                .isInstanceOf(AccountLockedException.class);
        assertThat(user.getStatus()).isEqualTo(UserStatus.LOCKED);
        assertThat(user.getLockedUntilUtc()).isEqualTo(FIXED_NOW.plus(Duration.ofMinutes(15)));

        // 6th attempt even with correct password is rejected while locked
        assertThatThrownBy(() -> authService.login("trader_hcm01", SYNTHETIC_PASSWORD, clientContext))
                .isInstanceOf(AccountLockedException.class);
    }

    @Test
    void unknownUsernameAndDisabledAccountReturnGenericUnauthorized() {
        when(userRepository.findByUsernameIgnoreCase("ghost_user")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login("ghost_user", "AnyPassword#123", clientContext))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid username or password.");

        UserEntity disabled = new UserEntity(
                UUID.randomUUID(),
                "disabled01",
                "Disabled User",
                "disabled01@tfx.local",
                passwordEncoder.encode(SYNTHETIC_PASSWORD),
                UserStatus.DISABLED,
                FIXED_NOW
        );
        when(userRepository.findByUsernameIgnoreCase("disabled01")).thenReturn(Optional.of(disabled));

        assertThatThrownBy(() -> authService.login("disabled01", SYNTHETIC_PASSWORD, clientContext))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid username or password.");
    }

    @Test
    void refreshRotatesActiveSessionAndReuseOfRotatedTokenRevokesEntireFamily() {
        UserEntity user = createSyntheticTrader();
        UUID familyId = UUID.randomUUID();
        String r1 = opaqueTokenGenerator.generateToken();
        String r1Hash = opaqueTokenGenerator.sha256Hex(r1);
        UserSessionEntity activeSession = new UserSessionEntity(
                UUID.randomUUID(),
                familyId,
                user.getUserId(),
                r1Hash,
                FIXED_NOW.minus(Duration.ofMinutes(10)),
                FIXED_NOW.plus(Duration.ofHours(7)),
                "10.0.x.x",
                "Browser"
        );

        when(userSessionRepository.findForUpdateByRefreshTokenHash(r1Hash)).thenReturn(Optional.of(activeSession));
        when(userRepository.findWithRolesAndDesksByUserId(user.getUserId())).thenReturn(Optional.of(user));

        // First refresh rotates R1 -> R2
        AuthTokenResult rotated = authService.refresh(r1, clientContext);
        assertThat(activeSession.getStatus()).isEqualTo(SessionStatus.ROTATED);
        assertThat(rotated.rawRefreshToken()).isNotEqualTo(r1);

        UserSessionEntity activeChild = new UserSessionEntity(
                UUID.randomUUID(),
                familyId,
                user.getUserId(),
                opaqueTokenGenerator.sha256Hex(rotated.rawRefreshToken()),
                FIXED_NOW,
                FIXED_NOW.plus(Duration.ofHours(8)),
                "10.0.x.x",
                "Browser"
        );
        when(userSessionRepository.findByFamilyId(familyId)).thenReturn(List.of(activeSession, activeChild));

        // Replay of R1 triggers Reuse Detection and revokes entire family including activeChild (R2)
        assertThatThrownBy(() -> authService.refresh(r1, clientContext))
                .isInstanceOf(TokenReuseDetectedException.class);

        assertThat(activeSession.getStatus()).isEqualTo(SessionStatus.COMPROMISED);
        assertThat(activeChild.getStatus()).isEqualTo(SessionStatus.REVOKED);
        assertThat(activeChild.getRevokeReason()).isEqualTo("TOKEN_REUSE");
        verify(userSessionRepository, atLeastOnce()).saveAll(any());
    }

    @Test
    void expiredRefreshSessionMarksExpiredAndRejects() {
        String rawToken = opaqueTokenGenerator.generateToken();
        String hash = opaqueTokenGenerator.sha256Hex(rawToken);
        UserSessionEntity expired = new UserSessionEntity(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                hash,
                FIXED_NOW.minus(Duration.ofHours(9)),
                FIXED_NOW.minus(Duration.ofHours(1)),
                "10.0.x.x",
                "Browser"
        );
        when(userSessionRepository.findForUpdateByRefreshTokenHash(hash)).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> authService.refresh(rawToken, clientContext))
                .isInstanceOf(InvalidTokenException.class);
        assertThat(expired.getStatus()).isEqualTo(SessionStatus.EXPIRED);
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
        assertThatThrownBy(() -> authService.revokeSession(otherTrader, targetSessionId, clientContext))
                .isInstanceOf(ForbiddenScopeException.class);
        assertThat(session.getStatus()).isEqualTo(SessionStatus.ACTIVE);

        AuthenticatedUser sysAdmin = new AuthenticatedUser(
                UUID.randomUUID(), "admin01", Set.of("SYSTEM_ADMIN"), Set.of("SESSION_ADMIN"), Set.of(), UUID.randomUUID()
        );
        boolean revokedOwn = authService.revokeSession(sysAdmin, targetSessionId, clientContext);
        assertThat(revokedOwn).isFalse();
        assertThat(session.getStatus()).isEqualTo(SessionStatus.REVOKED);
        assertThat(session.getRevokeReason()).isEqualTo("ADMIN_REVOKE");
    }

    private UserEntity createSyntheticTrader() {
        UserEntity user = new UserEntity(
                UUID.fromString("30000000-0000-4000-8000-000000000001"),
                "trader_hcm01",
                "Nguyen Minh An (Synthetic)",
                "trader.hcm01@tfx.local",
                passwordEncoder.encode(SYNTHETIC_PASSWORD),
                UserStatus.ACTIVE,
                FIXED_NOW
        );
        user.assignRoles(Set.of(new RoleEntity(
                UUID.fromString("10000000-0000-4000-8000-000000000001"),
                "FO_TRADER",
                "Front Office FX Trader"
        )));
        user.assignDesks(Set.of(new DeskEntity(
                UUID.fromString("20000000-0000-4000-8000-000000000001"),
                "FX_HCM",
                "Ho Chi Minh FX Spot Desk",
                "VN_HO",
                "ACTIVE",
                FIXED_NOW
        )));
        return user;
    }
}
