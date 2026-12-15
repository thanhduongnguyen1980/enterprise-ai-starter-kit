package com.enterprise.tfx.auth.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PermissionSodPolicyTest {

    private static final Instant NOW = Instant.parse("2026-12-16T00:00:00Z");

    @Test
    void enforcesAllSevenPermissionLevelSodRules() {
        RoleEntity custom = RoleEntity.createCustom(UUID.randomUUID(), "CUSTOM_ROLE", "Custom", null, null, NOW);
        DeskEntity activeDesk = new DeskEntity(UUID.randomUUID(), "FX_HCM", "HCM", "VN_HO", "ACTIVE", NOW);

        // SOD-01: FX Maker vs Checker / Post-Book Cancel
        assertSod(() -> PermissionSodPolicy.validateRolePermissionChange(
                custom, Set.of(PermissionCatalog.FX_DEAL_CREATE, PermissionCatalog.FX_DEAL_APPROVE)));
        assertSod(() -> PermissionSodPolicy.validateRolePermissionChange(
                custom, Set.of(PermissionCatalog.FX_DEAL_SUBMIT, PermissionCatalog.FX_DEAL_CANCEL_BOOKED)));

        // SOD-02: IAM/RBAC/Session writes vs FX Deal
        assertSod(() -> PermissionSodPolicy.validateRolePermissionChange(
                custom, Set.of(PermissionCatalog.USER_PASSWORD_RESET, PermissionCatalog.FX_DEAL_READ)));
        assertSod(() -> PermissionSodPolicy.validateRolePermissionChange(
                custom, Set.of(PermissionCatalog.ROLE_CREATE, PermissionCatalog.FX_DEAL_GLOBAL_READ)));

        // SOD-03: BOOK_STP_UPDATE vs FX execution
        assertSod(() -> PermissionSodPolicy.validateRolePermissionChange(
                custom, Set.of(PermissionCatalog.BOOK_STP_UPDATE, PermissionCatalog.FX_DEAL_CREATE)));

        // SOD-04: Auditor oversight (AUDIT_READ + FX_DEAL_GLOBAL_READ) vs any write
        assertSod(() -> PermissionSodPolicy.validateRolePermissionChange(
                custom, Set.of(PermissionCatalog.AUDIT_READ, PermissionCatalog.FX_DEAL_GLOBAL_READ, PermissionCatalog.REF_DATA_UPDATE)));

        // SOD-05: FO writers vs FX_DEAL_GLOBAL_READ
        assertSod(() -> PermissionSodPolicy.validateRolePermissionChange(
                custom, Set.of(PermissionCatalog.FX_DEAL_CREATE, PermissionCatalog.FX_DEAL_GLOBAL_READ)));

        // SOD-06: RefData mutation vs FX execution
        assertSod(() -> PermissionSodPolicy.validateRolePermissionChange(
                custom, Set.of(PermissionCatalog.REF_DATA_UPDATE, PermissionCatalog.FX_DEAL_APPROVE)));

        // SOD-07: DESK-scoped permission requires active desk
        assertThatThrownBy(() -> PermissionSodPolicy.validateUserEffectivePermissions(
                Set.of("CUSTOM_ROLE"), Set.of(PermissionCatalog.FX_DEAL_READ), List.of()
        ))
                .isInstanceOf(RoleSodViolationException.class)
                .extracting(ex -> ((RoleSodViolationException) ex).getErrorCode())
                .isEqualTo(UserManagementErrorCode.DESK_ASSIGNMENT_REQUIRED);

        assertThatCode(() -> PermissionSodPolicy.validateUserEffectivePermissions(
                Set.of("CUSTOM_ROLE"), Set.of(PermissionCatalog.FX_DEAL_READ), List.of(activeDesk)
        )).doesNotThrowAnyException();
    }

    @Test
    void enforcesLockedSystemAdminFloorAndLockedAuditorReadOnlyBoundaries() {
        RoleEntity sysAdmin = new RoleEntity(
                UUID.randomUUID(), "SYSTEM_ADMIN", "System Admin", null,
                true, PermissionPolicy.LOCKED_CORE_ADMIN, RoleStatus.ACTIVE, null, NOW
        );
        RoleEntity auditor = new RoleEntity(
                UUID.randomUUID(), "AUDITOR", "Auditor", null,
                true, PermissionPolicy.LOCKED_READ_ONLY, RoleStatus.ACTIVE, null, NOW
        );

        // Removing core floor permission from SYSTEM_ADMIN -> 403 SYSTEM_ROLE_PROTECTED
        assertThatThrownBy(() -> PermissionSodPolicy.validateRolePermissionChange(
                sysAdmin, Set.of(PermissionCatalog.USER_READ)
        ))
                .isInstanceOf(RoleManagementException.class)
                .extracting(ex -> ((RoleManagementException) ex).getErrorCode())
                .isEqualTo(RoleManagementErrorCode.SYSTEM_ROLE_PROTECTED);

        // Adding FX_DEAL_READ to SYSTEM_ADMIN -> 422 PERMISSION_SOD_VIOLATION
        Set<String> adminPlusFx = new java.util.HashSet<>(RoleAuthorityRegistry.resolveAuthorities("SYSTEM_ADMIN"));
        adminPlusFx.add(PermissionCatalog.FX_DEAL_READ);
        assertSod(() -> PermissionSodPolicy.validateRolePermissionChange(sysAdmin, adminPlusFx));

        // Adding any write permission to AUDITOR -> 422 PERMISSION_SOD_VIOLATION
        assertSod(() -> PermissionSodPolicy.validateRolePermissionChange(
                auditor, Set.of(PermissionCatalog.AUDIT_READ, PermissionCatalog.USER_LOCK)
        ));

        // Baseline seeded sets pass cleanly
        assertThatCode(() -> PermissionSodPolicy.validateRolePermissionChange(
                sysAdmin, RoleAuthorityRegistry.resolveAuthorities("SYSTEM_ADMIN")
        )).doesNotThrowAnyException();
        assertThatCode(() -> PermissionSodPolicy.validateRolePermissionChange(
                auditor, RoleAuthorityRegistry.resolveAuthorities("AUDITOR")
        )).doesNotThrowAnyException();
    }

    private static void assertSod(org.assertj.core.api.ThrowableAssert.ThrowingCallable callable) {
        assertThatThrownBy(callable)
                .isInstanceOf(RoleManagementException.class)
                .extracting(ex -> ((RoleManagementException) ex).getErrorCode())
                .isEqualTo(RoleManagementErrorCode.PERMISSION_SOD_VIOLATION);
    }
}
