package com.enterprise.tfx.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.enterprise.tfx.audit.AuditEventPublisher;
import com.enterprise.tfx.audit.AuditEventRecord;
import com.enterprise.tfx.auth.domain.PermissionCatalog;
import com.enterprise.tfx.auth.domain.PermissionEntity;
import com.enterprise.tfx.auth.domain.PermissionPolicy;
import com.enterprise.tfx.auth.domain.PermissionScope;
import com.enterprise.tfx.auth.domain.RoleAuthorityRegistry;
import com.enterprise.tfx.auth.domain.RoleEntity;
import com.enterprise.tfx.auth.domain.RoleManagementErrorCode;
import com.enterprise.tfx.auth.domain.RoleManagementException;
import com.enterprise.tfx.auth.domain.RoleStatus;
import com.enterprise.tfx.auth.domain.UserEntity;
import com.enterprise.tfx.auth.domain.UserStatus;
import com.enterprise.tfx.auth.infrastructure.PermissionRepository;
import com.enterprise.tfx.auth.infrastructure.RoleRepository;
import com.enterprise.tfx.auth.infrastructure.UserRepository;
import com.enterprise.tfx.auth.infrastructure.UserSessionRepository;
import com.enterprise.tfx.common.security.AuthenticatedUser;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

class RoleManagementServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T04:00:00Z");
    private static final UUID ADMIN_ID = UUID.fromString("30000000-0000-4000-8000-000000000009");

    private RoleRepository roleRepository;
    private PermissionRepository permissionRepository;
    private UserRepository userRepository;
    private UserSessionRepository userSessionRepository;
    private AuditEventPublisher auditEventPublisher;
    private RoleManagementService service;

    private final ClientContext clientContext = new ClientContext("10.0.x.x", "AdminConsole/1.0", "trace-rbac-01");
    private final AuthenticatedUser sysAdmin = new AuthenticatedUser(
            ADMIN_ID,
            "admin01",
            Set.of("SYSTEM_ADMIN"),
            RoleAuthorityRegistry.resolveAuthorities("SYSTEM_ADMIN"),
            Set.of(),
            UUID.randomUUID()
    );

    @BeforeEach
    void setUp() {
        roleRepository = mock(RoleRepository.class);
        permissionRepository = mock(PermissionRepository.class);
        userRepository = mock(UserRepository.class);
        userSessionRepository = mock(UserSessionRepository.class);
        auditEventPublisher = mock(AuditEventPublisher.class);
        AuthAuditLogger auditLogger = new AuthAuditLogger(auditEventPublisher);
        Clock fixedClock = Clock.fixed(NOW, ZoneOffset.UTC);
        UserSessionService userSessionService = new UserSessionService(
                userRepository, userSessionRepository, auditLogger, fixedClock
        );
        RoleAccessGuard accessGuard = new RoleAccessGuard(roleRepository, auditLogger);
        service = new RoleManagementService(
                roleRepository,
                permissionRepository,
                userRepository,
                userSessionService,
                accessGuard,
                auditLogger,
                fixedClock
        );
    }

    @Test
    void createRoleStartsWithZeroPermissionsAndBlocksReservedSystemPrefix() {
        when(roleRepository.existsByCodeIgnoreCase("HELPDESK_OPS")).thenReturn(false);
        when(roleRepository.saveAndFlush(any(RoleEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        RoleDetailResponse created = service.createRole(
                sysAdmin, "helpdesk_ops", "Helpdesk Operator", "Password reset only", "Ticket #501", clientContext
        );

        assertThat(created.code()).isEqualTo("HELPDESK_OPS");
        assertThat(created.isSystem()).isFalse();
        assertThat(created.permissionPolicy()).isEqualTo("CUSTOM");
        assertThat(created.authorities()).isEmpty();

        assertThatThrownBy(() -> service.createRole(
                sysAdmin, "SYSTEM_HELPER", "Reserved", null, "Ticket #502", clientContext
        ))
                .isInstanceOf(RoleManagementException.class)
                .extracting(ex -> ((RoleManagementException) ex).getErrorCode())
                .isEqualTo(RoleManagementErrorCode.SYSTEM_ROLE_PROTECTED);
    }

    @Test
    void updateRolePermissionsValidatesMultiRoleUserUnionRevokesSessionsAndAuditsDiff() {
        UUID roleId = UUID.randomUUID();
        RoleEntity customRole = RoleEntity.createCustom(roleId, "HELPDESK_OPS", "Helpdesk", null, ADMIN_ID, NOW);
        PermissionEntity userRead = perm(PermissionCatalog.USER_READ, "USER", "READ", PermissionScope.GLOBAL);
        PermissionEntity pwdReset = perm(PermissionCatalog.USER_PASSWORD_RESET, "USER", "UPDATE", PermissionScope.GLOBAL);

        when(roleRepository.findForUpdateByRoleId(roleId)).thenReturn(Optional.of(customRole));
        when(permissionRepository.findByCodeInAndActiveTrue(List.of(PermissionCatalog.USER_PASSWORD_RESET, PermissionCatalog.USER_READ)))
                .thenReturn(List.of(userRead, pwdReset));
        when(userRepository.findAllWithRolesAndDesksByRoleId(roleId)).thenReturn(List.of());
        when(roleRepository.saveAndFlush(any(RoleEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userSessionRepository.revokeActiveSessionsByRoleId(eq(roleId), eq("ROLE_PERMISSIONS_CHANGED"), eq(NOW)))
                .thenReturn(3);

        // Stale version rejected
        assertThatThrownBy(() -> service.updateRolePermissions(
                sysAdmin, roleId, List.of("USER_READ"), "Ticket #503", 99L, clientContext
        )).isInstanceOf(ObjectOptimisticLockingFailureException.class);

        UpdateRolePermissionsResponse response = service.updateRolePermissions(
                sysAdmin, roleId, List.of("USER_READ", "USER_PASSWORD_RESET"), "Grant helpdesk permissions", 0L, clientContext
        );

        assertThat(response.role().authorities()).containsExactly("USER_PASSWORD_RESET", "USER_READ");
        assertThat(response.revokedSessionsCount()).isEqualTo(3L);

        ArgumentCaptor<AuditEventRecord> captor = ArgumentCaptor.forClass(AuditEventRecord.class);
        verify(auditEventPublisher).publish(captor.capture());
        assertThat(captor.getValue().action()).isEqualTo("ROLE_PERMISSIONS_UPDATED");
        assertThat(captor.getValue().redactedDiff().get("revokedSessionsCount")).isEqualTo(3);
    }

    @Test
    void updateRolePermissionsRejectsWhenAffectedUserMultiRoleUnionViolatesSod() {
        UUID roleAId = UUID.randomUUID();
        RoleEntity roleA = RoleEntity.createCustom(roleAId, "DESK_VIEWER", "Desk Viewer", null, ADMIN_ID, NOW);
        RoleEntity roleB = RoleEntity.createCustom(UUID.randomUUID(), "FX_MAKER_CUSTOM", "FX Maker", null, ADMIN_ID, NOW);
        roleB.replacePermissions(List.of(perm(PermissionCatalog.FX_DEAL_CREATE, "FX_DEAL", "CREATE", PermissionScope.DESK)), ADMIN_ID, NOW);

        UserEntity affectedUser = new UserEntity(
                UUID.randomUUID(), "dual_user", "Dual User", "dual@tfx.local", "hash", UserStatus.ACTIVE, NOW
        );
        affectedUser.assignRoles(Set.of(roleA, roleB));

        PermissionEntity fxApprove = perm(PermissionCatalog.FX_DEAL_APPROVE, "FX_DEAL", "APPROVE", PermissionScope.DESK);
        when(roleRepository.findForUpdateByRoleId(roleAId)).thenReturn(Optional.of(roleA));
        when(permissionRepository.findByCodeInAndActiveTrue(List.of(PermissionCatalog.FX_DEAL_APPROVE)))
                .thenReturn(List.of(fxApprove));
        when(userRepository.findAllWithRolesAndDesksByRoleId(roleAId)).thenReturn(List.of(affectedUser));

        assertThatThrownBy(() -> service.updateRolePermissions(
                sysAdmin, roleAId, List.of("FX_DEAL_APPROVE"), "Attempt unsafe union", 0L, clientContext
        ))
                .isInstanceOf(RoleManagementException.class)
                .extracting(ex -> ((RoleManagementException) ex).getErrorCode())
                .isEqualTo(RoleManagementErrorCode.PERMISSION_SOD_VIOLATION);

        verify(auditEventPublisher).publishIndependent(any());
    }

    @Test
    void deleteRoleProtectsSystemRolesAndRolesInUse() {
        UUID sysRoleId = UUID.randomUUID();
        RoleEntity sysRole = new RoleEntity(
                sysRoleId, "FO_TRADER", "Trader", null, true, PermissionPolicy.MODIFIABLE_WITH_SOD, RoleStatus.ACTIVE, null, NOW
        );
        when(roleRepository.findForUpdateByRoleId(sysRoleId)).thenReturn(Optional.of(sysRole));

        assertThatThrownBy(() -> service.deleteRole(sysAdmin, sysRoleId, 0L, "Try delete system", clientContext))
                .isInstanceOf(RoleManagementException.class)
                .extracting(ex -> ((RoleManagementException) ex).getErrorCode())
                .isEqualTo(RoleManagementErrorCode.SYSTEM_ROLE_PROTECTED);

        UUID customId = UUID.randomUUID();
        RoleEntity customRole = RoleEntity.createCustom(customId, "TEMP_ROLE", "Temp", null, ADMIN_ID, NOW);
        when(roleRepository.findForUpdateByRoleId(customId)).thenReturn(Optional.of(customRole));
        when(userRepository.countAllUsersByRoleId(customId)).thenReturn(2L);

        assertThatThrownBy(() -> service.deleteRole(sysAdmin, customId, 0L, "Try delete assigned", clientContext))
                .isInstanceOf(RoleManagementException.class)
                .extracting(ex -> ((RoleManagementException) ex).getErrorCode())
                .isEqualTo(RoleManagementErrorCode.ROLE_IN_USE);

        when(userRepository.countAllUsersByRoleId(customId)).thenReturn(0L);
        service.deleteRole(sysAdmin, customId, 0L, "Decommission unused role", clientContext);
        verify(roleRepository).delete(customRole);
    }

    private static PermissionEntity perm(String code, String resource, String action, PermissionScope scope) {
        return new PermissionEntity(UUID.randomUUID(), code, resource, action, scope, code, false, true, NOW);
    }
}
