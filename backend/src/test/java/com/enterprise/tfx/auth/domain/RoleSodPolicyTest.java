package com.enterprise.tfx.auth.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RoleSodPolicyTest {

    private static final Instant NOW = Instant.parse("2026-12-15T04:00:00Z");

    @Test
    void rejectsAllApprovedBankingSodConflictCombinations() {
        assertSodViolation(Set.of("SYSTEM_ADMIN", "FO_TRADER"));
        assertSodViolation(Set.of("SYSTEM_ADMIN", "FO_SUPERVISOR"));
        assertSodViolation(Set.of("SYSTEM_ADMIN", "MO_RISK"));
        assertSodViolation(Set.of("SYSTEM_ADMIN", "AUDITOR"));
        assertSodViolation(Set.of("FO_TRADER", "FO_SUPERVISOR"));
        assertSodViolation(Set.of("FO_TRADER", "MO_RISK"));
        assertSodViolation(Set.of("AUDITOR", "FO_TRADER"));
        assertSodViolation(Set.of("AUDITOR", "FO_SUPERVISOR"));
    }

    @Test
    void acceptsValidSingleAndNonConflictingRoleCombinations() {
        assertThatCode(() -> RoleSodPolicy.validateRoleCombination(Set.of("SYSTEM_ADMIN"))).doesNotThrowAnyException();
        assertThatCode(() -> RoleSodPolicy.validateRoleCombination(Set.of("FO_TRADER"))).doesNotThrowAnyException();
        assertThatCode(() -> RoleSodPolicy.validateRoleCombination(Set.of("FO_SUPERVISOR"))).doesNotThrowAnyException();
        assertThatCode(() -> RoleSodPolicy.validateRoleCombination(Set.of("AUDITOR"))).doesNotThrowAnyException();
        assertThatCode(() -> RoleSodPolicy.validateRoleCombination(Set.of("BO_OPERATOR", "FINANCE_VIEWER")))
                .doesNotThrowAnyException();
    }

    @Test
    void enforcesActiveDeskRequirementForFrontOfficeRolesAndBlocksInactiveDesks() {
        DeskEntity activeDesk = new DeskEntity(UUID.randomUUID(), "FX_HCM", "HCM Desk", "VN_HO", "ACTIVE", NOW);
        DeskEntity inactiveDesk = new DeskEntity(UUID.randomUUID(), "FX_OLD", "Closed Desk", "VN_HO", "INACTIVE", NOW);

        assertThatThrownBy(() -> RoleSodPolicy.validateDeskAssignment(Set.of("FO_TRADER"), List.of()))
                .isInstanceOf(RoleSodViolationException.class)
                .extracting(ex -> ((RoleSodViolationException) ex).getErrorCode())
                .isEqualTo(UserManagementErrorCode.DESK_ASSIGNMENT_REQUIRED);

        assertThatThrownBy(() -> RoleSodPolicy.validateDeskAssignment(Set.of("FO_SUPERVISOR"), List.of(inactiveDesk)))
                .isInstanceOf(RoleSodViolationException.class)
                .extracting(ex -> ((RoleSodViolationException) ex).getErrorCode())
                .isEqualTo(UserManagementErrorCode.INVALID_ROLE_OR_DESK);

        assertThatCode(() -> RoleSodPolicy.validateDeskAssignment(Set.of("FO_TRADER"), List.of(activeDesk)))
                .doesNotThrowAnyException();
        assertThatCode(() -> RoleSodPolicy.validateDeskAssignment(Set.of("SYSTEM_ADMIN"), List.of()))
                .doesNotThrowAnyException();
    }

    @Test
    void grantsGranularAdminAuthoritiesToSystemAdminAndReadOnlyAuthoritiesToAuditor() {
        Set<String> adminAuthorities = RoleAuthorityRegistry.resolveAuthorities("SYSTEM_ADMIN");
        assertThat(adminAuthorities)
                .contains("USER_READ", "USER_CREATE", "USER_ROLE_ASSIGN", "ROLE_PERMISSION_UPDATE", "AUDIT_READ", "SESSION_REVOKE")
                .doesNotContain("FX_DEAL_READ", "FX_DEAL_CREATE", "FX_DEAL_APPROVE");

        Set<String> auditorAuthorities = RoleAuthorityRegistry.resolveAuthorities("AUDITOR");
        assertThat(auditorAuthorities)
                .contains("USER_READ", "ROLE_READ", "AUDIT_READ", "SESSION_GLOBAL_READ")
                .doesNotContain("USER_CREATE", "ROLE_PERMISSION_UPDATE", "SESSION_REVOKE");

        Set<String> traderAuthorities = RoleAuthorityRegistry.resolveAuthorities("FO_TRADER");
        assertThat(traderAuthorities)
                .contains("FX_DEAL_READ", "FX_DEAL_CREATE", "FX_DEAL_SUBMIT")
                .doesNotContain("USER_READ", "USER_CREATE", "FX_DEAL_APPROVE");
    }

    private static void assertSodViolation(Set<String> roles) {
        assertThatThrownBy(() -> RoleSodPolicy.validateRoleCombination(roles))
                .isInstanceOf(RoleSodViolationException.class)
                .extracting(ex -> ((RoleSodViolationException) ex).getErrorCode())
                .isEqualTo(UserManagementErrorCode.ROLE_SOD_VIOLATION);
    }
}
