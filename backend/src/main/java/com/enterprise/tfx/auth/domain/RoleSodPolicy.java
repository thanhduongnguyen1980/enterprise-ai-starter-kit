package com.enterprise.tfx.auth.domain;

import java.util.Collection;
import java.util.Set;

/**
 * Pure domain validator enforcing banking Segregation of Duties (SoD) role exclusivity rules
 * and Front Office active desk assignment constraints.
 */
public final class RoleSodPolicy {

    private static final Set<String> FRONT_OFFICE_ROLES = Set.of(
            RoleAuthorityRegistry.ROLE_FO_TRADER,
            RoleAuthorityRegistry.ROLE_FO_SUPERVISOR
    );

    private static final Set<String> WRITE_PRIVILEGE_ROLES = Set.of(
            RoleAuthorityRegistry.ROLE_SYSTEM_ADMIN,
            RoleAuthorityRegistry.ROLE_FO_TRADER,
            RoleAuthorityRegistry.ROLE_FO_SUPERVISOR
    );

    private RoleSodPolicy() {
    }

    public static void validateRoleCombination(Set<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            throw new RoleSodViolationException(
                    UserManagementErrorCode.INVALID_ROLE_OR_DESK,
                    "At least one valid role must be assigned."
            );
        }

        if (roleCodes.contains(RoleAuthorityRegistry.ROLE_SYSTEM_ADMIN) && roleCodes.size() > 1) {
            throw new RoleSodViolationException(
                    UserManagementErrorCode.ROLE_SOD_VIOLATION,
                    "SYSTEM_ADMIN cannot be combined with business or audit roles (Segregation of Duties)."
            );
        }

        if (roleCodes.contains(RoleAuthorityRegistry.ROLE_FO_TRADER)
                && roleCodes.contains(RoleAuthorityRegistry.ROLE_FO_SUPERVISOR)) {
            throw new RoleSodViolationException(
                    UserManagementErrorCode.ROLE_SOD_VIOLATION,
                    "FO_TRADER and FO_SUPERVISOR cannot be assigned to the same user (Maker-Checker SoD)."
            );
        }

        if (roleCodes.contains(RoleAuthorityRegistry.ROLE_FO_TRADER)
                && roleCodes.contains(RoleAuthorityRegistry.ROLE_MO_RISK)) {
            throw new RoleSodViolationException(
                    UserManagementErrorCode.ROLE_SOD_VIOLATION,
                    "FO_TRADER and MO_RISK cannot be assigned to the same user (Limit Control SoD)."
            );
        }

        if (roleCodes.contains(RoleAuthorityRegistry.ROLE_AUDITOR)
                && roleCodes.stream().anyMatch(WRITE_PRIVILEGE_ROLES::contains)) {
            throw new RoleSodViolationException(
                    UserManagementErrorCode.ROLE_SOD_VIOLATION,
                    "AUDITOR is strictly read-only and cannot be combined with write or administrative roles."
            );
        }
    }

    public static boolean requiresDeskAssignment(Set<String> roleCodes) {
        return roleCodes != null && roleCodes.stream().anyMatch(FRONT_OFFICE_ROLES::contains);
    }

    public static void validateDeskAssignment(Set<String> roleCodes, Collection<DeskEntity> assignedDesks) {
        if (assignedDesks != null) {
            boolean hasInactiveDesk = assignedDesks.stream().anyMatch(desk -> !desk.isActive());
            if (hasInactiveDesk) {
                throw new RoleSodViolationException(
                        UserManagementErrorCode.INVALID_ROLE_OR_DESK,
                        "Inactive desks cannot be assigned to a user."
                );
            }
        }

        if (requiresDeskAssignment(roleCodes)) {
            boolean hasActiveDesk = assignedDesks != null && assignedDesks.stream().anyMatch(DeskEntity::isActive);
            if (!hasActiveDesk) {
                throw new RoleSodViolationException(
                        UserManagementErrorCode.DESK_ASSIGNMENT_REQUIRED,
                        "Front Office roles (FO_TRADER, FO_SUPERVISOR) require at least one ACTIVE desk assignment."
                );
            }
        }
    }
}
