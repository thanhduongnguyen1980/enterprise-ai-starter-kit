package com.enterprise.tfx.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.enterprise.tfx.audit.AuditEventPublisher;
import com.enterprise.tfx.audit.AuditEventRecord;
import com.enterprise.tfx.auth.domain.AccountLockedException;
import com.enterprise.tfx.auth.domain.DeskEntity;
import com.enterprise.tfx.auth.domain.InvalidCredentialsException;
import com.enterprise.tfx.auth.domain.InvalidTokenException;
import com.enterprise.tfx.auth.domain.PasswordPolicyViolationException;
import com.enterprise.tfx.auth.domain.PermissionEntity;
import com.enterprise.tfx.auth.domain.PermissionScope;
import com.enterprise.tfx.auth.domain.RoleAuthorityRegistry;
import com.enterprise.tfx.auth.domain.RoleEntity;
import com.enterprise.tfx.auth.domain.SessionStatus;
import com.enterprise.tfx.auth.domain.TempPasswordExpiredException;
import com.enterprise.tfx.auth.domain.TokenReuseDetectedException;
import com.enterprise.tfx.auth.domain.UserEntity;
import com.enterprise.tfx.auth.domain.UserSessionEntity;
import com.enterprise.tfx.auth.domain.UserStatus;
import com.enterprise.tfx.auth.infrastructure.AuthProperties;
import com.enterprise.tfx.auth.infrastructure.JwtTokenService;
import com.enterprise.tfx.auth.infrastructure.OpaqueTokenGenerator;
import com.enterprise.tfx.auth.infrastructure.UserRepository;
import com.enterprise.tfx.auth.infrastructure.UserSessionRepository;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

class AuthServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-14T08:00:00Z");
    private static final String SYNTHETIC_PASSWORD = "Synthetic#2026Login!";

    private UserRepository userRepository;
    private UserSessionRepository userSessionRepository;
    private UserSessionService userSessionService;
    private PasswordEncoder passwordEncoder;
    private JwtTokenService jwtTokenService;
    private OpaqueTokenGenerator opaqueTokenGenerator;
    private AuditEventPublisher auditEventPublisher;
    private AuthService authService;

    private final ClientContext clientContext = new ClientContext("10.0.x.x", "Vitest-Client/1.0", "trace-auth-01");

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        userSessionRepository = mock(UserSessionRepository.class);
        // Cost 4 in unit test keeps BCrypt verification fast while exercising real BCrypt matching.
        passwordEncoder = new BCryptPasswordEncoder(4);
        AuthProperties authProperties = AuthProperties.ephemeralForTesting();
        Clock fixedClock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        jwtTokenService = new JwtTokenService(authProperties, new ObjectMapper(), fixedClock);
        opaqueTokenGenerator = new OpaqueTokenGenerator();
        auditEventPublisher = mock(AuditEventPublisher.class);
        AuthAuditLogger auditLogger = new AuthAuditLogger(auditEventPublisher);
        userSessionService = new UserSessionService(
                userRepository,
                userSessionRepository,
                auditLogger,
                fixedClock
        );
        PlatformTransactionManager noOpTxManager = new PlatformTransactionManager() {
            @Override
            public TransactionStatus getTransaction(TransactionDefinition definition) {
                return new SimpleTransactionStatus();
            }

            @Override
            public void commit(TransactionStatus status) {
            }

            @Override
            public void rollback(TransactionStatus status) {
            }
        };
        authService = new AuthService(
                userRepository,
                userSessionRepository,
                userSessionService,
                passwordEncoder,
                jwtTokenService,
                opaqueTokenGenerator,
                auditLogger,
                authProperties,
                fixedClock,
                noOpTxManager
        );
        
        // Default mock for pessimistic read - delegates to regular find
        when(userRepository.findWithRolesAndDesksByUserIdPessimisticRead(any()))
                .thenAnswer(inv -> userRepository.findWithRolesAndDesksByUserId(inv.getArgument(0)));
        when(userRepository.findWithRolesAndDesksByUserIdPessimisticWrite(any()))
                .thenAnswer(inv -> userRepository.findWithRolesAndDesksByUserId(inv.getArgument(0)));
    }

    @Test
    void loginSuccessIssuesRs256AccessJwtStoresHashedRefreshTokenAndAuditsInTransactionWithoutSecrets() {
        UserEntity user = createSyntheticTrader();
        when(userRepository.findByUsernameIgnoreCase("trader_hcm01")).thenReturn(Optional.of(user));
        when(userRepository.findWithRolesAndDesksByUserIdPessimisticRead(user.getUserId())).thenReturn(Optional.of(user));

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
        assertThat(savedSession.getExpiresAtUtc()).isEqualTo(FIXED_NOW.plus(Duration.ofHours(2)));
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
        when(userRepository.findWithRolesAndDesksByUserIdPessimisticRead(user.getUserId())).thenReturn(Optional.of(user));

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
        verify(auditEventPublisher, atLeastOnce()).publishIndependent(any());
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
        verify(auditEventPublisher, atLeastOnce()).publishIndependent(any());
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
        when(userRepository.findWithRolesAndDesksByUserIdPessimisticRead(user.getUserId())).thenReturn(Optional.of(user));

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
        verify(auditEventPublisher).publishIndependent(any());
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
        verify(auditEventPublisher).publishIndependent(any());
    }

    @Test
    void refreshCapsNewSessionExpiryAtFamilyAbsoluteLifetime() {
        UserEntity user = createSyntheticTrader();
        UUID familyId = UUID.randomUUID();
        String rawToken = opaqueTokenGenerator.generateToken();
        String hash = opaqueTokenGenerator.sha256Hex(rawToken);
        Instant familyOrigin = FIXED_NOW.minus(Duration.ofHours(7)).minus(Duration.ofMinutes(30));

        UserSessionEntity activeSession = new UserSessionEntity(
                UUID.randomUUID(),
                familyId,
                user.getUserId(),
                hash,
                FIXED_NOW.minus(Duration.ofMinutes(30)),
                FIXED_NOW.plus(Duration.ofMinutes(90)),
                "10.0.x.x",
                "Browser"
        );
        when(userSessionRepository.findForUpdateByRefreshTokenHash(hash)).thenReturn(Optional.of(activeSession));
        when(userSessionRepository.findFamilyOriginIssuedAtUtc(familyId)).thenReturn(Optional.of(familyOrigin));
        when(userRepository.findWithRolesAndDesksByUserId(user.getUserId())).thenReturn(Optional.of(user));
        when(userRepository.findWithRolesAndDesksByUserIdPessimisticRead(user.getUserId())).thenReturn(Optional.of(user));

        authService.refresh(rawToken, clientContext);

        ArgumentCaptor<UserSessionEntity> captor = ArgumentCaptor.forClass(UserSessionEntity.class);
        verify(userSessionRepository, org.mockito.Mockito.times(2)).save(captor.capture());
        UserSessionEntity childSession = captor.getAllValues().get(1);
        assertThat(childSession.getFamilyId()).isEqualTo(familyId);
        // Idle TTL is 2h, but family absolute cap (origin + 8h) leaves only 30m
        assertThat(childSession.getExpiresAtUtc()).isEqualTo(FIXED_NOW.plus(Duration.ofMinutes(30)));
    }

    @Test
    void refreshRejectsAndMarksExpiredWhenFamilyAbsoluteLifetimeReached() {
        UUID familyId = UUID.randomUUID();
        String rawToken = opaqueTokenGenerator.generateToken();
        String hash = opaqueTokenGenerator.sha256Hex(rawToken);
        Instant familyOrigin = FIXED_NOW.minus(Duration.ofHours(8));

        // Individual session is NOT idle-expired yet, but family reached 8h hard cap
        UserSessionEntity activeSession = new UserSessionEntity(
                UUID.randomUUID(),
                familyId,
                UUID.randomUUID(),
                hash,
                FIXED_NOW.minus(Duration.ofMinutes(15)),
                FIXED_NOW.plus(Duration.ofMinutes(105)),
                "10.0.x.x",
                "Browser"
        );
        when(userSessionRepository.findForUpdateByRefreshTokenHash(hash)).thenReturn(Optional.of(activeSession));
        when(userSessionRepository.findFamilyOriginIssuedAtUtc(familyId)).thenReturn(Optional.of(familyOrigin));

        assertThatThrownBy(() -> authService.refresh(rawToken, clientContext))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessageContaining("maximum lifetime");
        assertThat(activeSession.getStatus()).isEqualTo(SessionStatus.EXPIRED);

        ArgumentCaptor<AuditEventRecord> auditCaptor = ArgumentCaptor.forClass(AuditEventRecord.class);
        verify(auditEventPublisher).publishIndependent(auditCaptor.capture());
        assertThat(auditCaptor.getValue().action()).isEqualTo("TOKEN_REFRESH_FAILED");
        assertThat(auditCaptor.getValue().redactedDiff()).containsEntry("reason", "SESSION_ABSOLUTE_EXPIRED");
    }

    @Test
    void loginRejectsAdminLockedAccountAndExpiredTemporaryPassword() {
        UserEntity adminLocked = createSyntheticTrader();
        adminLocked.adminLock(UUID.randomUUID(), "Security investigation", FIXED_NOW.minus(Duration.ofHours(1)));
        when(userRepository.findByUsernameIgnoreCase("trader_hcm01")).thenReturn(Optional.of(adminLocked));
        when(userRepository.findWithRolesAndDesksByUserIdPessimisticRead(adminLocked.getUserId())).thenReturn(Optional.of(adminLocked));

        assertThatThrownBy(() -> authService.login("trader_hcm01", SYNTHETIC_PASSWORD, clientContext))
                .isInstanceOf(AccountLockedException.class)
                .hasMessageContaining("administrator");

        UserEntity expiredTempUser = createSyntheticTrader();
        expiredTempUser.applyTemporaryPassword(
                passwordEncoder.encode(SYNTHETIC_PASSWORD),
                FIXED_NOW.minus(Duration.ofMinutes(1)),
                UUID.randomUUID(),
                FIXED_NOW.minus(Duration.ofHours(25))
        );
        when(userRepository.findByUsernameIgnoreCase("trader_hcm01")).thenReturn(Optional.of(expiredTempUser));
        when(userRepository.findWithRolesAndDesksByUserIdPessimisticRead(expiredTempUser.getUserId())).thenReturn(Optional.of(expiredTempUser));

        assertThatThrownBy(() -> authService.login("trader_hcm01", SYNTHETIC_PASSWORD, clientContext))
                .isInstanceOf(TempPasswordExpiredException.class);
    }

    @Test
    void changePasswordClearsMustChangeFlagRevokesSessionsAndAuditsWithoutSecrets() {
        UserEntity user = createSyntheticTrader();
        user.applyTemporaryPassword(
                passwordEncoder.encode(SYNTHETIC_PASSWORD),
                FIXED_NOW.plus(Duration.ofHours(24)),
                UUID.randomUUID(),
                FIXED_NOW
        );
        UserSessionEntity activeSession = new UserSessionEntity(
                UUID.randomUUID(),
                UUID.randomUUID(),
                user.getUserId(),
                opaqueTokenGenerator.sha256Hex("active-rt"),
                FIXED_NOW,
                FIXED_NOW.plus(Duration.ofHours(8)),
                "10.0.x.x",
                "Browser"
        );
        when(userRepository.findWithRolesAndDesksByUserId(user.getUserId())).thenReturn(Optional.of(user));
        when(userRepository.findWithRolesAndDesksByUserIdPessimisticRead(user.getUserId())).thenReturn(Optional.of(user));
        when(userSessionRepository.findByUserIdAndStatusOrderByIssuedAtUtcDesc(user.getUserId(), SessionStatus.ACTIVE))
                .thenReturn(List.of(activeSession));

        AuthenticatedUser principal = new AuthenticatedUser(
                user.getUserId(),
                user.getUsername(),
                Set.of("FO_TRADER"),
                Set.of("FX_DEAL_READ"),
                Set.of(),
                activeSession.getSessionId(),
                true
        );

        String newPassword = "BrandNew#2026Strong!";
        authService.changePassword(principal, SYNTHETIC_PASSWORD, newPassword, clientContext);

        assertThat(user.isMustChangePassword()).isFalse();
        assertThat(user.getTempPasswordExpiresAtUtc()).isNull();
        assertThat(passwordEncoder.matches(newPassword, user.getPasswordHash())).isTrue();
        assertThat(activeSession.getStatus()).isEqualTo(SessionStatus.REVOKED);
        assertThat(activeSession.getRevokeReason()).isEqualTo("PASSWORD_CHANGED");

        ArgumentCaptor<AuditEventRecord> auditCaptor = ArgumentCaptor.forClass(AuditEventRecord.class);
        verify(auditEventPublisher).publish(auditCaptor.capture());
        AuditEventRecord audit = auditCaptor.getValue();
        assertThat(audit.action()).isEqualTo("PASSWORD_CHANGED");
        assertThat(audit.redactedDiff().toString())
                .doesNotContain(SYNTHETIC_PASSWORD)
                .doesNotContain(newPassword);
    }

    @Test
    void changePasswordRejectsWrongCurrentPasswordWeakNewPasswordAndReusedPassword() {
        UserEntity user = createSyntheticTrader();
        when(userRepository.findWithRolesAndDesksByUserId(user.getUserId())).thenReturn(Optional.of(user));
        when(userRepository.findWithRolesAndDesksByUserIdPessimisticRead(user.getUserId())).thenReturn(Optional.of(user));
        AuthenticatedUser principal = new AuthenticatedUser(
                user.getUserId(), user.getUsername(), Set.of("FO_TRADER"), Set.of("FX_DEAL_READ"), Set.of(), UUID.randomUUID()
        );

        assertThatThrownBy(() -> authService.changePassword(principal, "WrongCurrent#1", "NewValid#2026Pass!", clientContext))
                .isInstanceOf(InvalidCredentialsException.class);

        assertThatThrownBy(() -> authService.changePassword(principal, SYNTHETIC_PASSWORD, "weak", clientContext))
                .isInstanceOf(PasswordPolicyViolationException.class);

        assertThatThrownBy(() -> authService.changePassword(principal, SYNTHETIC_PASSWORD, SYNTHETIC_PASSWORD, clientContext))
                .isInstanceOf(PasswordPolicyViolationException.class);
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
        RoleEntity traderRole = new RoleEntity(
                UUID.fromString("10000000-0000-4000-8000-000000000001"),
                "FO_TRADER",
                "Front Office FX Trader"
        );
        traderRole.replacePermissions(
                RoleAuthorityRegistry.resolveAuthorities("FO_TRADER").stream()
                        .map(code -> new PermissionEntity(
                                UUID.nameUUIDFromBytes(code.getBytes()),
                                code,
                                "FX_DEAL",
                                "ACTION",
                                PermissionScope.DESK,
                                code,
                                false,
                                true,
                                FIXED_NOW
                        ))
                        .toList(),
                null,
                FIXED_NOW
        );
        user.assignRoles(Set.of(traderRole));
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
