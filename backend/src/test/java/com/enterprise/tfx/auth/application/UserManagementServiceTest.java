package com.enterprise.tfx.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.enterprise.tfx.audit.AuditEventPublisher;
import com.enterprise.tfx.audit.AuditEventRecord;
import com.enterprise.tfx.auth.domain.AdminProtectionException;
import com.enterprise.tfx.auth.domain.DeskEntity;
import com.enterprise.tfx.auth.domain.InvalidUserStatusTransitionException;
import com.enterprise.tfx.auth.domain.PasswordPolicyValidator;
import com.enterprise.tfx.auth.domain.PermissionEntity;
import com.enterprise.tfx.auth.domain.PermissionPolicy;
import com.enterprise.tfx.auth.domain.PermissionScope;
import com.enterprise.tfx.auth.domain.RoleAuthorityRegistry;
import com.enterprise.tfx.auth.domain.RoleEntity;
import com.enterprise.tfx.auth.domain.RoleManagementErrorCode;
import com.enterprise.tfx.auth.domain.RoleManagementException;
import com.enterprise.tfx.auth.domain.RoleSodViolationException;
import com.enterprise.tfx.auth.domain.RoleStatus;
import com.enterprise.tfx.auth.domain.SessionStatus;
import com.enterprise.tfx.auth.domain.TemporaryPasswordGenerator;
import com.enterprise.tfx.auth.domain.UserAlreadyExistsException;
import com.enterprise.tfx.auth.domain.UserEntity;
import com.enterprise.tfx.auth.domain.UserLockType;
import com.enterprise.tfx.auth.domain.UserManagementErrorCode;
import com.enterprise.tfx.auth.domain.UserSessionEntity;
import com.enterprise.tfx.auth.domain.UserStatus;
import com.enterprise.tfx.auth.infrastructure.DeskRepository;
import com.enterprise.tfx.auth.infrastructure.OpaqueTokenGenerator;
import com.enterprise.tfx.auth.infrastructure.RoleRepository;
import com.enterprise.tfx.auth.infrastructure.UserRepository;
import com.enterprise.tfx.auth.infrastructure.UserSearchRepository;
import com.enterprise.tfx.auth.infrastructure.UserSessionRepository;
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
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class UserManagementServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-15T04:00:00Z");
    private static final UUID ADMIN_ID = UUID.fromString("30000000-0000-4000-8000-000000000009");
    private static final UUID TARGET_ID = UUID.fromString("30000000-0000-4000-8000-000000000001");
    private static final UUID DESK_HCM_ID = UUID.fromString("20000000-0000-4000-8000-000000000001");
    private static final UUID DESK_HN_ID = UUID.fromString("20000000-0000-4000-8000-000000000002");

    private UserRepository userRepository;
    private UserSearchRepository userSearchRepository;
    private RoleRepository roleRepository;
    private DeskRepository deskRepository;
    private UserSessionRepository userSessionRepository;
    private UserSessionService userSessionService;
    private PasswordEncoder passwordEncoder;
    private AuditEventPublisher auditEventPublisher;
    private UserManagementService service;
    private UserQueryService queryService;

    private final ClientContext clientContext = new ClientContext("10.0.x.x", "AdminConsole/1.0", "trace-um-01");
    private final OpaqueTokenGenerator opaqueTokenGenerator = new OpaqueTokenGenerator();

    private final AuthenticatedUser systemAdmin = new AuthenticatedUser(
            ADMIN_ID,
            "admin01",
            Set.of("SYSTEM_ADMIN"),
            RoleAuthorityRegistry.resolveAuthorities("SYSTEM_ADMIN"),
            Set.of(),
            UUID.randomUUID()
    );

    private final AuthenticatedUser auditor = new AuthenticatedUser(
            UUID.fromString("30000000-0000-4000-8000-000000000008"),
            "auditor01",
            Set.of("AUDITOR"),
            RoleAuthorityRegistry.resolveAuthorities("AUDITOR"),
            Set.of(),
            UUID.randomUUID()
    );

    private final RoleEntity traderRole = roleWithBaselinePermissions(
            "10000000-0000-4000-8000-000000000001", "FO_TRADER", "Front Office FX Trader", PermissionPolicy.MODIFIABLE_WITH_SOD
    );
    private final RoleEntity supervisorRole = roleWithBaselinePermissions(
            "10000000-0000-4000-8000-000000000002", "FO_SUPERVISOR", "Front Office FX Supervisor", PermissionPolicy.MODIFIABLE_WITH_SOD
    );
    private final RoleEntity moRiskRole = roleWithBaselinePermissions(
            "10000000-0000-4000-8000-000000000003", "MO_RISK", "Middle Office Risk Officer", PermissionPolicy.MODIFIABLE_WITH_SOD
    );
    private final RoleEntity adminRole = roleWithBaselinePermissions(
            "10000000-0000-4000-8000-000000000007", "SYSTEM_ADMIN", "System & Security Administrator", PermissionPolicy.LOCKED_CORE_ADMIN
    );
    private final DeskEntity deskHcm = new DeskEntity(DESK_HCM_ID, "FX_HCM", "HCM Desk", "VN_HO", "ACTIVE", FIXED_NOW);
    private final DeskEntity deskHn = new DeskEntity(DESK_HN_ID, "FX_HN", "HN Desk", "VN_HO", "ACTIVE", FIXED_NOW);

    private static RoleEntity roleWithBaselinePermissions(
            String id,
            String code,
            String name,
            PermissionPolicy policy
    ) {
        RoleEntity role = new RoleEntity(
                UUID.fromString(id), code, name, null, true, policy, RoleStatus.ACTIVE, null, FIXED_NOW
        );
        List<PermissionEntity> perms = RoleAuthorityRegistry.resolveAuthorities(code).stream()
                .map(permCode -> new PermissionEntity(
                        UUID.nameUUIDFromBytes(permCode.getBytes()),
                        permCode,
                        permCode.substring(0, permCode.indexOf('_')),
                        "ACTION",
                        permCode.startsWith("FX_DEAL_") && !permCode.equals("FX_DEAL_GLOBAL_READ")
                                ? PermissionScope.DESK
                                : PermissionScope.GLOBAL,
                        permCode,
                        false,
                        true,
                        FIXED_NOW
                ))
                .toList();
        role.replacePermissions(perms, null, FIXED_NOW);
        return role;
    }

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        userSearchRepository = mock(UserSearchRepository.class);
        roleRepository = mock(RoleRepository.class);
        deskRepository = mock(DeskRepository.class);
        userSessionRepository = mock(UserSessionRepository.class);
        passwordEncoder = new BCryptPasswordEncoder(4);
        auditEventPublisher = mock(AuditEventPublisher.class);
        AuthAuditLogger auditLogger = new AuthAuditLogger(auditEventPublisher);
        Clock fixedClock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        userSessionService = new UserSessionService(
                userRepository, userSessionRepository, auditLogger, fixedClock
        );
        UserAccessGuard accessGuard = new UserAccessGuard(
                userRepository, roleRepository, deskRepository, auditLogger
        );
        queryService = new UserQueryService(
                userSearchRepository,
                roleRepository,
                deskRepository,
                userSessionService,
                accessGuard,
                fixedClock
        );
        service = new UserManagementService(
                userRepository,
                accessGuard,
                userSessionService,
                passwordEncoder,
                new TemporaryPasswordGenerator(),
                auditLogger,
                fixedClock
        );
    }

    @Test
    void createUserGeneratesTempPasswordHashesWithBcryptEnforcesMustChangeAndAuditsMaskedEmailWithoutSecrets() {
        when(roleRepository.findForUpdateByCodeIn(Set.of("FO_TRADER"))).thenReturn(List.of(traderRole));
        when(deskRepository.findAllById(Set.of(DESK_HCM_ID))).thenReturn(List.of(deskHcm));
        when(userRepository.existsByUsernameIgnoreCase("new_trader01")).thenReturn(false);
        when(userRepository.existsByEmailIgnoreCase("new.trader01@tfx.local")).thenReturn(false);
        when(userRepository.saveAndFlush(any(UserEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateUserResponse response = service.createUser(
                systemAdmin,
                "New_Trader01",
                "Le Quang Minh (Synthetic)",
                "New.Trader01@TFX.local",
                List.of("fo_trader"),
                List.of(DESK_HCM_ID),
                clientContext
        );

        assertThat(response.user().username()).isEqualTo("new_trader01");
        assertThat(response.user().email()).isEqualTo("new.trader01@tfx.local");
        assertThat(response.user().status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(response.user().mustChangePassword()).isTrue();
        assertThat(response.temporaryPassword()).hasSize(16);
        assertThat(PasswordPolicyValidator.isValid(response.temporaryPassword())).isTrue();
        assertThat(response.temporaryPasswordExpiresAtUtc()).isEqualTo(FIXED_NOW.plus(Duration.ofHours(24)));
        assertThat(response.toString()).doesNotContain(response.temporaryPassword());

        ArgumentCaptor<UserEntity> savedCaptor = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).saveAndFlush(savedCaptor.capture());
        UserEntity saved = savedCaptor.getValue();
        assertThat(passwordEncoder.matches(response.temporaryPassword(), saved.getPasswordHash())).isTrue();
        assertThat(saved.getPasswordHash()).isNotEqualTo(response.temporaryPassword());
        assertThat(saved.getCreatedBy()).isEqualTo(ADMIN_ID);

        ArgumentCaptor<AuditEventRecord> auditCaptor = ArgumentCaptor.forClass(AuditEventRecord.class);
        verify(auditEventPublisher).publish(auditCaptor.capture());
        AuditEventRecord audit = auditCaptor.getValue();
        assertThat(audit.action()).isEqualTo("USER_CREATED");
        assertThat(audit.resourceType()).isEqualTo("USER");
        assertThat(audit.outcome()).isEqualTo(AuditEventRecord.AuditOutcome.SUCCESS);
        assertThat(audit.redactedDiff().get("email")).isEqualTo("n***@tfx.local");
        assertThat(audit.redactedDiff().toString())
                .doesNotContain(response.temporaryPassword())
                .doesNotContain(saved.getPasswordHash());
    }

    @Test
    void createUserRejectsDuplicatesConcurrentInsertRaceAndSodViolationsWithIndependentAudit() {
        // SoD conflict: FO_TRADER + MO_RISK (SOD-05: FO writers + FX_DEAL_GLOBAL_READ)
        when(roleRepository.findForUpdateByCodeIn(Set.of("FO_TRADER", "MO_RISK"))).thenReturn(List.of(traderRole, moRiskRole));
        when(deskRepository.findAllById(Set.of(DESK_HCM_ID))).thenReturn(List.of(deskHcm));
        assertThatThrownBy(() -> service.createUser(
                systemAdmin, "conflict01", "Conflict User", "conflict@tfx.local",
                List.of("FO_TRADER", "MO_RISK"), List.of(DESK_HCM_ID), clientContext
        ))
                .isInstanceOf(RoleManagementException.class)
                .extracting(ex -> ((RoleManagementException) ex).getErrorCode())
                .isEqualTo(RoleManagementErrorCode.PERMISSION_SOD_VIOLATION);

        // Concurrent DB unique violation -> 409 USER_ALREADY_EXISTS
        when(roleRepository.findForUpdateByCodeIn(Set.of("FO_TRADER"))).thenReturn(List.of(traderRole));
        when(deskRepository.findAllById(Set.of(DESK_HCM_ID))).thenReturn(List.of(deskHcm));
        when(userRepository.existsByUsernameIgnoreCase("race_user")).thenReturn(false);
        when(userRepository.existsByEmailIgnoreCase("race@tfx.local")).thenReturn(false);
        when(userRepository.saveAndFlush(any(UserEntity.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key value violates unique constraint"));

        assertThatThrownBy(() -> service.createUser(
                systemAdmin, "race_user", "Race User", "race@tfx.local",
                List.of("FO_TRADER"), List.of(DESK_HCM_ID), clientContext
        ))
                .isInstanceOf(UserAlreadyExistsException.class);

        verify(auditEventPublisher, org.mockito.Mockito.times(2)).publishIndependent(any());
    }

    @Test
    void updateUserChecksOptimisticVersionUpdatesProfileAndRevokesSessionsWhenDesksChange() {
        UserEntity target = createTraderEntity(TARGET_ID, "trader_hcm01");
        UserSessionEntity activeSession = activeSessionFor(TARGET_ID);
        when(userRepository.findWithRolesAndDesksByUserId(TARGET_ID)).thenReturn(Optional.of(target));
        when(deskRepository.findAllById(Set.of(DESK_HN_ID))).thenReturn(List.of(deskHn));
        when(userRepository.existsByEmailIgnoreCaseAndUserIdNot("updated.trader@tfx.local", TARGET_ID))
                .thenReturn(false);
        when(userSessionRepository.findByUserIdAndStatusOrderByIssuedAtUtcDesc(TARGET_ID, SessionStatus.ACTIVE))
                .thenReturn(List.of(activeSession));
        when(userRepository.saveAndFlush(any(UserEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        // Stale expectedVersion -> OptimisticLockingFailureException (409 CONCURRENT_MODIFICATION)
        assertThatThrownBy(() -> service.updateUser(
                systemAdmin, TARGET_ID, "Updated Name", "updated.trader@tfx.local",
                List.of(DESK_HN_ID), 99L, clientContext
        )).isInstanceOf(ObjectOptimisticLockingFailureException.class);

        AdminUserDetailResponse updated = service.updateUser(
                systemAdmin, TARGET_ID, "Updated Name", "updated.trader@tfx.local",
                List.of(DESK_HN_ID), 0L, clientContext
        );

        assertThat(updated.fullName()).isEqualTo("Updated Name");
        assertThat(updated.email()).isEqualTo("updated.trader@tfx.local");
        assertThat(updated.desks()).extracting(DeskSummaryResponse::code).containsExactly("FX_HN");
        assertThat(activeSession.getStatus()).isEqualTo(SessionStatus.REVOKED);
        assertThat(activeSession.getRevokeReason()).isEqualTo("ADMIN_DESK_SCOPE_CHANGED");

        ArgumentCaptor<AuditEventRecord> auditCaptor = ArgumentCaptor.forClass(AuditEventRecord.class);
        verify(auditEventPublisher).publish(auditCaptor.capture());
        assertThat(auditCaptor.getValue().action()).isEqualTo("USER_UPDATED");
        assertThat(auditCaptor.getValue().redactedDiff().toString())
                .doesNotContain("updated.trader@tfx.local")
                .doesNotContain("Synthetic Trader")
                .doesNotContain("Updated Name");
        @SuppressWarnings("unchecked")
        java.util.Map<String, Object> beforeAudit =
                (java.util.Map<String, Object>) auditCaptor.getValue().redactedDiff().get("before");
        @SuppressWarnings("unchecked")
        java.util.Map<String, Object> afterAudit =
                (java.util.Map<String, Object>) auditCaptor.getValue().redactedDiff().get("after");
        assertThat(beforeAudit.get("fullName")).isEqualTo("S*** T***");
        assertThat(afterAudit.get("fullName")).isEqualTo("U*** N***");
    }

    @Test
    void updateUserRolesBlocksSelfDemotionBlocksLastAdminWithForUpdateAndRevokesSessionsOnSuccess() {
        UserEntity adminEntity = createAdminEntity(ADMIN_ID, "admin01");
        when(userRepository.findWithRolesAndDesksByUserId(ADMIN_ID)).thenReturn(Optional.of(adminEntity));

        // 1. Self-role downgrade blocked (403)
        assertThatThrownBy(() -> service.updateUserRoles(
                systemAdmin, ADMIN_ID, List.of("AUDITOR"), List.of(), "Self demotion test", 0L, clientContext
        ))
                .isInstanceOf(AdminProtectionException.class)
                .extracting(ex -> ((AdminProtectionException) ex).getErrorCode())
                .isEqualTo(UserManagementErrorCode.SELF_ROLE_DOWNGRADE_NOT_ALLOWED);

        // 2. Last active admin demotion blocked with FOR UPDATE lock (409)
        UUID otherAdminId = UUID.randomUUID();
        UserEntity otherAdmin = createAdminEntity(otherAdminId, "admin02");
        when(userRepository.findWithRolesAndDesksByUserId(otherAdminId)).thenReturn(Optional.of(otherAdmin));
        when(roleRepository.findForUpdateByCodeIn(Set.of("MO_RISK"))).thenReturn(List.of(moRiskRole));
        when(roleRepository.findForUpdateByCode("SYSTEM_ADMIN")).thenReturn(Optional.of(adminRole));
        when(userRepository.countActiveUsersByRoleCode("SYSTEM_ADMIN")).thenReturn(1L);

        assertThatThrownBy(() -> service.updateUserRoles(
                systemAdmin, otherAdminId, List.of("MO_RISK"), List.of(), "Demote last admin", 0L, clientContext
        ))
                .isInstanceOf(AdminProtectionException.class)
                .extracting(ex -> ((AdminProtectionException) ex).getErrorCode())
                .isEqualTo(UserManagementErrorCode.LAST_ADMIN_PROTECTION);
        verify(roleRepository).findForUpdateByCode("SYSTEM_ADMIN");

        // 3. Valid role change from FO_TRADER -> FO_SUPERVISOR revokes sessions and audits USER_ROLE_CHANGED
        UserEntity trader = createTraderEntity(TARGET_ID, "trader_hcm01");
        UserSessionEntity activeSession = activeSessionFor(TARGET_ID);
        when(userRepository.findWithRolesAndDesksByUserId(TARGET_ID)).thenReturn(Optional.of(trader));
        when(roleRepository.findForUpdateByCodeIn(Set.of("FO_SUPERVISOR"))).thenReturn(List.of(supervisorRole));
        when(userSessionRepository.findByUserIdAndStatusOrderByIssuedAtUtcDesc(TARGET_ID, SessionStatus.ACTIVE))
                .thenReturn(List.of(activeSession));

        AdminUserDetailResponse result = service.updateUserRoles(
                systemAdmin, TARGET_ID, List.of("FO_SUPERVISOR"), null, "Promoted to desk supervisor", 0L, clientContext
        );

        assertThat(result.roles()).containsExactly("FO_SUPERVISOR");
        assertThat(activeSession.getStatus()).isEqualTo(SessionStatus.REVOKED);
        assertThat(activeSession.getRevokeReason()).isEqualTo("ADMIN_ROLE_CHANGED");

        ArgumentCaptor<AuditEventRecord> auditCaptor = ArgumentCaptor.forClass(AuditEventRecord.class);
        verify(auditEventPublisher).publish(auditCaptor.capture());
        assertThat(auditCaptor.getValue().action()).isEqualTo("USER_ROLE_CHANGED");
    }

    @Test
    void lockAndUnlockEnforceSelfProtectionLastAdminLockRevokeSessionsAndGuardDisabledAccounts() {
        // 1. Self-lock denied (403)
        assertThatThrownBy(() -> service.lockUser(systemAdmin, ADMIN_ID, "Self lock", 0L, clientContext))
                .isInstanceOf(AdminProtectionException.class)
                .extracting(ex -> ((AdminProtectionException) ex).getErrorCode())
                .isEqualTo(UserManagementErrorCode.SELF_ACCOUNT_LOCK_NOT_ALLOWED);

        // 2. Last active admin lock denied (409) after FOR UPDATE
        UUID otherAdminId = UUID.randomUUID();
        UserEntity otherAdmin = createAdminEntity(otherAdminId, "admin02");
        when(userRepository.findWithRolesAndDesksByUserId(otherAdminId)).thenReturn(Optional.of(otherAdmin));
        when(roleRepository.findForUpdateByCode("SYSTEM_ADMIN")).thenReturn(Optional.of(adminRole));
        when(userRepository.countActiveUsersByRoleCode("SYSTEM_ADMIN")).thenReturn(1L);

        assertThatThrownBy(() -> service.lockUser(systemAdmin, otherAdminId, "Lock last admin", 0L, clientContext))
                .isInstanceOf(AdminProtectionException.class)
                .extracting(ex -> ((AdminProtectionException) ex).getErrorCode())
                .isEqualTo(UserManagementErrorCode.LAST_ADMIN_PROTECTION);

        // 3. Valid lock revokes all active sessions immediately and records metadata
        UserEntity trader = createTraderEntity(TARGET_ID, "trader_hcm01");
        UserSessionEntity activeSession = activeSessionFor(TARGET_ID);
        when(userRepository.findWithRolesAndDesksByUserId(TARGET_ID)).thenReturn(Optional.of(trader));
        when(userSessionRepository.findByUserIdAndStatusOrderByIssuedAtUtcDesc(TARGET_ID, SessionStatus.ACTIVE))
                .thenReturn(List.of(activeSession));

        AdminUserDetailResponse locked = service.lockUser(
                systemAdmin, TARGET_ID, "Suspected credential compromise", 0L, clientContext
        );
        assertThat(locked.status()).isEqualTo(UserStatus.LOCKED);
        assertThat(locked.lockType()).isEqualTo(UserLockType.PERMANENT_ADMIN);
        assertThat(locked.lockedBy()).isEqualTo(ADMIN_ID);
        assertThat(locked.lockedReason()).isEqualTo("Suspected credential compromise");
        assertThat(locked.lockedAtUtc()).isEqualTo(FIXED_NOW);
        assertThat(activeSession.getStatus()).isEqualTo(SessionStatus.REVOKED);
        assertThat(activeSession.getRevokeReason()).isEqualTo("ADMIN_USER_LOCKED");

        // 4. Locking already permanently locked account -> 409 USER_ALREADY_LOCKED
        assertThatThrownBy(() -> service.lockUser(systemAdmin, TARGET_ID, "Duplicate lock", 0L, clientContext))
                .isInstanceOf(InvalidUserStatusTransitionException.class)
                .extracting(ex -> ((InvalidUserStatusTransitionException) ex).getErrorCode())
                .isEqualTo(UserManagementErrorCode.USER_ALREADY_LOCKED);

        // 5. Unlock restores ACTIVE and clears lock metadata
        AdminUserDetailResponse unlocked = service.unlockUser(
                systemAdmin, TARGET_ID, "Investigation cleared", 0L, clientContext
        );
        assertThat(unlocked.status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(unlocked.lockType()).isEqualTo(UserLockType.NONE);
        assertThat(unlocked.lockedReason()).isNull();
        assertThat(unlocked.lockedBy()).isNull();

        // 6. Unlocking already active account -> 409 USER_NOT_LOCKED
        assertThatThrownBy(() -> service.unlockUser(systemAdmin, TARGET_ID, "Already active", 0L, clientContext))
                .isInstanceOf(InvalidUserStatusTransitionException.class)
                .extracting(ex -> ((InvalidUserStatusTransitionException) ex).getErrorCode())
                .isEqualTo(UserManagementErrorCode.USER_NOT_LOCKED);
    }

    @Test
    void resetUserPasswordRotatesHashForcesChangeRevokesSessionsAuditsWithoutSecretAndBlocksAdminLockedOrSelf() {
        // 1. Self reset blocked (403)
        assertThatThrownBy(() -> service.resetUserPassword(systemAdmin, ADMIN_ID, "Self reset", 0L, clientContext))
                .isInstanceOf(AdminProtectionException.class)
                .extracting(ex -> ((AdminProtectionException) ex).getErrorCode())
                .isEqualTo(UserManagementErrorCode.SELF_PASSWORD_RESET_NOT_ALLOWED);

        // 2. Admin-locked account cannot reset password until unlocked (409)
        UserEntity trader = createTraderEntity(TARGET_ID, "trader_hcm01");
        trader.adminLock(ADMIN_ID, "Suspended", FIXED_NOW);
        when(userRepository.findWithRolesAndDesksByUserId(TARGET_ID)).thenReturn(Optional.of(trader));

        assertThatThrownBy(() -> service.resetUserPassword(systemAdmin, TARGET_ID, "Reset locked", 0L, clientContext))
                .isInstanceOf(InvalidUserStatusTransitionException.class)
                .extracting(ex -> ((InvalidUserStatusTransitionException) ex).getErrorCode())
                .isEqualTo(UserManagementErrorCode.INVALID_USER_STATUS_TRANSITION);

        // 3. Active user reset succeeds, revokes sessions, never leaks password in audit
        trader.adminUnlock(ADMIN_ID, FIXED_NOW);
        UserSessionEntity activeSession = activeSessionFor(TARGET_ID);
        when(userSessionRepository.findByUserIdAndStatusOrderByIssuedAtUtcDesc(TARGET_ID, SessionStatus.ACTIVE))
                .thenReturn(List.of(activeSession));

        ResetUserPasswordResponse response = service.resetUserPassword(
                systemAdmin, TARGET_ID, "User forgot password (ticket #102)", 0L, clientContext
        );

        assertThat(response.userId()).isEqualTo(TARGET_ID);
        assertThat(response.temporaryPassword()).hasSize(16);
        assertThat(PasswordPolicyValidator.isValid(response.temporaryPassword())).isTrue();
        assertThat(response.mustChangePassword()).isTrue();
        assertThat(response.revokedSessionsCount()).isEqualTo(1);
        assertThat(response.toString()).doesNotContain(response.temporaryPassword());
        assertThat(passwordEncoder.matches(response.temporaryPassword(), trader.getPasswordHash())).isTrue();
        assertThat(activeSession.getStatus()).isEqualTo(SessionStatus.REVOKED);
        assertThat(activeSession.getRevokeReason()).isEqualTo("ADMIN_PASSWORD_RESET");

        ArgumentCaptor<AuditEventRecord> auditCaptor = ArgumentCaptor.forClass(AuditEventRecord.class);
        verify(auditEventPublisher).publish(auditCaptor.capture());
        AuditEventRecord audit = auditCaptor.getValue();
        assertThat(audit.action()).isEqualTo("USER_PASSWORD_RESET");
        assertThat(audit.redactedDiff().toString())
                .doesNotContain(response.temporaryPassword())
                .doesNotContain(trader.getPasswordHash());
    }

    @Test
    void auditorCanReadUsersAndReferenceDataButIsDeniedWriteOperationsAtServiceLayer() {
        UserEntity trader = createTraderEntity(TARGET_ID, "trader_hcm01");
        when(userRepository.findWithRolesAndDesksByUserId(TARGET_ID)).thenReturn(Optional.of(trader));
        when(userSessionRepository.countActiveSessionsByUserId(TARGET_ID, FIXED_NOW)).thenReturn(2L);

        AdminUserDetailResponse detail = queryService.getUser(auditor, TARGET_ID);
        assertThat(detail.username()).isEqualTo("trader_hcm01");
        assertThat(detail.activeSessionCount()).isEqualTo(2L);

        assertThatThrownBy(() -> service.lockUser(auditor, TARGET_ID, "Unauthorized lock", 0L, clientContext))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.createUser(
                auditor, "blocked_user", "Blocked", "b@tfx.local", List.of("AUDITOR"), List.of(), clientContext
        )).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void mutatingAdminOperationsFlushBeforeReturningUpdatedOptimisticVersion() throws Exception {
        UserEntity trader = createTraderEntity(TARGET_ID, "trader_hcm01");
        setEntityVersion(trader, 0L);
        when(userRepository.findWithRolesAndDesksByUserId(TARGET_ID)).thenReturn(Optional.of(trader));
        when(roleRepository.findForUpdateByCodeIn(Set.of("FO_SUPERVISOR"))).thenReturn(List.of(supervisorRole));
        when(userSessionRepository.findByUserIdAndStatusOrderByIssuedAtUtcDesc(TARGET_ID, SessionStatus.ACTIVE))
                .thenReturn(List.of());
        when(userRepository.saveAndFlush(any(UserEntity.class))).thenAnswer(inv -> {
            UserEntity entity = inv.getArgument(0);
            long current = entity.getVersion() == null ? 0L : entity.getVersion();
            setEntityVersion(entity, current + 1L);
            return entity;
        });

        AdminUserDetailResponse afterRoleChange = service.updateUserRoles(
                systemAdmin, TARGET_ID, List.of("FO_SUPERVISOR"), null, "Promote trader", 0L, clientContext
        );
        assertThat(afterRoleChange.version()).isEqualTo(1L);

        AdminUserDetailResponse afterLock = service.lockUser(
                systemAdmin, TARGET_ID, "Security hold", 1L, clientContext
        );
        assertThat(afterLock.version()).isEqualTo(2L);

        AdminUserDetailResponse afterUnlock = service.unlockUser(
                systemAdmin, TARGET_ID, "Hold cleared", 2L, clientContext
        );
        assertThat(afterUnlock.version()).isEqualTo(3L);

        service.resetUserPassword(systemAdmin, TARGET_ID, "Helpdesk ticket #42", 3L, clientContext);
        verify(userRepository, org.mockito.Mockito.times(4)).saveAndFlush(trader);
    }

    private void setEntityVersion(UserEntity entity, Long version) throws Exception {
        java.lang.reflect.Field field = UserEntity.class.getDeclaredField("version");
        field.setAccessible(true);
        field.set(entity, version);
    }

    private UserEntity createTraderEntity(UUID id, String username) {
        UserEntity user = new UserEntity(
                id, username, "Synthetic Trader", username + "@tfx.local",
                passwordEncoder.encode("Synthetic#2026Login!"), UserStatus.ACTIVE, FIXED_NOW
        );
        user.assignRoles(Set.of(traderRole));
        user.assignDesks(Set.of(deskHcm));
        return user;
    }

    private UserEntity createAdminEntity(UUID id, String username) {
        UserEntity user = new UserEntity(
                id, username, "Synthetic Admin", username + "@tfx.local",
                passwordEncoder.encode("Synthetic#2026Login!"), UserStatus.ACTIVE, FIXED_NOW
        );
        user.assignRoles(Set.of(adminRole));
        return user;
    }

    private UserSessionEntity activeSessionFor(UUID userId) {
        return new UserSessionEntity(
                UUID.randomUUID(),
                UUID.randomUUID(),
                userId,
                opaqueTokenGenerator.sha256Hex("refresh-" + userId),
                FIXED_NOW.minus(Duration.ofMinutes(5)),
                FIXED_NOW.plus(Duration.ofHours(7)),
                "10.0.x.x",
                "Chrome/131"
        );
    }
}
