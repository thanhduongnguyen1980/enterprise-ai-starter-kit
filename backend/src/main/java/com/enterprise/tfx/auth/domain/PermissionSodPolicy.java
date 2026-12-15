package com.enterprise.tfx.auth.domain;

import com.enterprise.tfx.common.api.DomainErrorCategory;
import java.util.Collection;
import java.util.Set;

/**
 * Pure domain validator enforcing Permission-Level Segregation of Duties (SOD-01..07)
 * and protected system-role boundaries (ADR-0007 / docs/security/rbac-permission-catalog.md).
 */
public final class PermissionSodPolicy {

    private PermissionSodPolicy() {
    }

    /**
     * Validates a target permission set on a single role before persisting role_permissions.
     */
    public static void validateRolePermissionChange(RoleEntity role, Set<String> targetPermissions) {
        Set<String> perms = targetPermissions == null ? Set.of() : targetPermissions;

        if (role.getPermissionPolicy() == PermissionPolicy.LOCKED_CORE_ADMIN) {
            if (!perms.containsAll(PermissionCatalog.SYSTEM_ADMIN_REQUIRED_FLOOR)) {
                throw new RoleManagementException(
                        DomainErrorCategory.FORBIDDEN,
                        RoleManagementErrorCode.SYSTEM_ROLE_PROTECTED,
                        "SYSTEM_ADMIN must retain core governance permissions: "
                                + String.join(", ", PermissionCatalog.SYSTEM_ADMIN_REQUIRED_FLOOR.stream().sorted().toList())
                );
            }
            if (intersects(perms, PermissionCatalog.FX_DEAL_ALL)) {
                throw new RoleManagementException(
                        DomainErrorCategory.UNPROCESSABLE_ENTITY,
                        RoleManagementErrorCode.PERMISSION_SOD_VIOLATION,
                        "SYSTEM_ADMIN cannot hold any FX_DEAL_* permissions (SOD-02)."
                );
            }
        }

        if (role.getPermissionPolicy() == PermissionPolicy.LOCKED_READ_ONLY
                && intersects(perms, PermissionCatalog.ALL_WRITE_PERMISSIONS)) {
            throw new RoleManagementException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    RoleManagementErrorCode.PERMISSION_SOD_VIOLATION,
                    "AUDITOR is strictly read-only and cannot be granted write or administrative permissions (SOD-04)."
            );
        }

        validatePermissionSetInvariants(Set.of(role.getCode()), perms);
    }

    /**
     * Validates the union of effective permissions and desk scope across all roles assigned to a user.
     */
    public static void validateUserEffectivePermissions(
            Set<String> roleCodes,
            Set<String> effectivePermissions,
            Collection<DeskEntity> assignedDesks
    ) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            throw new RoleSodViolationException(
                    UserManagementErrorCode.INVALID_ROLE_OR_DESK,
                    "At least one valid ACTIVE role must be assigned."
            );
        }

        if (roleCodes.contains(RoleAuthorityRegistry.ROLE_SYSTEM_ADMIN) && roleCodes.size() > 1) {
            throw new RoleManagementException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    RoleManagementErrorCode.PERMISSION_SOD_VIOLATION,
                    "SYSTEM_ADMIN cannot be combined with business or audit roles (Segregation of Duties)."
            );
        }

        Set<String> perms = effectivePermissions == null ? Set.of() : effectivePermissions;
        validatePermissionSetInvariants(roleCodes, perms);
        validateDeskScope(perms, assignedDesks);
    }

    /**
     * Evaluates SOD-01 through SOD-06 on any effective permission set.
     */
    public static void validatePermissionSetInvariants(Set<String> roleCodes, Set<String> permissions) {
        if (permissions == null || permissions.isEmpty()) {
            return;
        }

        // SOD-01: FX Maker vs FX Checker
        if (intersects(permissions, PermissionCatalog.FX_DEAL_MAKER)
                && intersects(permissions, PermissionCatalog.FX_DEAL_CHECKER)) {
            throw new RoleManagementException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    RoleManagementErrorCode.PERMISSION_SOD_VIOLATION,
                    "SOD-01 violation: FX Maker permissions cannot be combined with FX Checker/Post-Book Cancel permissions."
            );
        }

        // SOD-02: IAM/RBAC/Session Write Admin vs FX Business
        if (intersects(permissions, PermissionCatalog.IAM_ADMIN_WRITES)
                && intersects(permissions, PermissionCatalog.FX_DEAL_ALL)) {
            throw new RoleManagementException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    RoleManagementErrorCode.PERMISSION_SOD_VIOLATION,
                    "SOD-02 violation: IAM, RBAC, or Session administrative write permissions cannot be combined with FX Deal permissions."
            );
        }

        // SOD-03: Book STP Control vs FX Execution
        if (permissions.contains(PermissionCatalog.BOOK_STP_UPDATE)
                && intersects(permissions, PermissionCatalog.FX_DEAL_EXECUTION)) {
            throw new RoleManagementException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    RoleManagementErrorCode.PERMISSION_SOD_VIOLATION,
                    "SOD-03 violation: BOOK_STP_UPDATE cannot be combined with FX execution permissions."
            );
        }

        // SOD-04: Auditor role OR (AUDIT_READ + FX_DEAL_GLOBAL_READ) vs any write permission
        boolean isAuditorProfile = (roleCodes != null && roleCodes.contains(RoleAuthorityRegistry.ROLE_AUDITOR))
                || (permissions.contains(PermissionCatalog.AUDIT_READ)
                        && permissions.contains(PermissionCatalog.FX_DEAL_GLOBAL_READ));
        if (isAuditorProfile && intersects(permissions, PermissionCatalog.ALL_WRITE_PERMISSIONS)) {
            throw new RoleManagementException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    RoleManagementErrorCode.PERMISSION_SOD_VIOLATION,
                    "SOD-04 violation: Auditor oversight profiles are strictly read-only and cannot hold write permissions."
            );
        }

        // SOD-05: Front Office Writers vs Global FX Read
        if (intersects(permissions, PermissionCatalog.FX_DEAL_FO_WRITERS)
                && permissions.contains(PermissionCatalog.FX_DEAL_GLOBAL_READ)) {
            throw new RoleManagementException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    RoleManagementErrorCode.PERMISSION_SOD_VIOLATION,
                    "SOD-05 violation: Front Office trading/approval permissions cannot be combined with FX_DEAL_GLOBAL_READ (Desk Anti-IDOR)."
            );
        }

        // SOD-06: Reference Data Mutation vs FX Trade Execution
        if (intersects(permissions, PermissionCatalog.REF_DATA_WRITES)
                && intersects(permissions, PermissionCatalog.FX_DEAL_TRADE_CONTROLS)) {
            throw new RoleManagementException(
                    DomainErrorCategory.UNPROCESSABLE_ENTITY,
                    RoleManagementErrorCode.PERMISSION_SOD_VIOLATION,
                    "SOD-06 violation: Reference data mutation permissions cannot be combined with FX trade capture or approval permissions."
            );
        }
    }

    /**
     * SOD-07: Any DESK-scoped effective permission requires at least one ACTIVE desk on the user.
     */
    public static boolean requiresDeskAssignment(Set<String> effectivePermissions) {
        return effectivePermissions != null && intersects(effectivePermissions, PermissionCatalog.DESK_SCOPED_PERMISSIONS);
    }

    public static void validateDeskScope(Set<String> effectivePermissions, Collection<DeskEntity> assignedDesks) {
        if (assignedDesks != null) {
            boolean hasInactiveDesk = assignedDesks.stream().anyMatch(desk -> !desk.isActive());
            if (hasInactiveDesk) {
                throw new RoleSodViolationException(
                        UserManagementErrorCode.INVALID_ROLE_OR_DESK,
                        "Inactive desks cannot be assigned to a user."
                );
            }
        }

        if (requiresDeskAssignment(effectivePermissions)) {
            boolean hasActiveDesk = assignedDesks != null && assignedDesks.stream().anyMatch(DeskEntity::isActive);
            if (!hasActiveDesk) {
                throw new RoleSodViolationException(
                        UserManagementErrorCode.DESK_ASSIGNMENT_REQUIRED,
                        "SOD-07 violation: Users with DESK-scoped FX permissions require at least one ACTIVE desk assignment."
                );
            }
        }
    }

    private static boolean intersects(Set<String> left, Set<String> right) {
        for (String item : left) {
            if (right.contains(item)) {
                return true;
            }
        }
        return false;
    }
}
