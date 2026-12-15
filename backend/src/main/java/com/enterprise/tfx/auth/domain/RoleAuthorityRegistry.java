package com.enterprise.tfx.auth.domain;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Canonical system role code constants and baseline permission reference (ADR-0007).
 * Runtime authorization reads dynamically from DB-backed {@code roles -> role_permissions -> permissions}.
 */
public final class RoleAuthorityRegistry {

    public static final String ROLE_FO_TRADER = "FO_TRADER";
    public static final String ROLE_FO_SUPERVISOR = "FO_SUPERVISOR";
    public static final String ROLE_MO_RISK = "MO_RISK";
    public static final String ROLE_BO_OPERATOR = "BO_OPERATOR";
    public static final String ROLE_FINANCE_VIEWER = "FINANCE_VIEWER";
    public static final String ROLE_AUDITOR = "AUDITOR";
    public static final String ROLE_SYSTEM_ADMIN = "SYSTEM_ADMIN";

    private static final Map<String, Set<String>> BASELINE_ROLE_PERMISSIONS = Map.of(
            ROLE_FO_TRADER, Set.of(
                    PermissionCatalog.REF_DATA_READ,
                    PermissionCatalog.FX_DEAL_READ,
                    PermissionCatalog.FX_DEAL_CREATE,
                    PermissionCatalog.FX_DEAL_UPDATE,
                    PermissionCatalog.FX_DEAL_SUBMIT,
                    PermissionCatalog.FX_DEAL_CANCEL
            ),
            ROLE_FO_SUPERVISOR, Set.of(
                    PermissionCatalog.REF_DATA_READ,
                    PermissionCatalog.FX_DEAL_READ,
                    PermissionCatalog.FX_DEAL_APPROVE,
                    PermissionCatalog.FX_DEAL_CANCEL,
                    PermissionCatalog.FX_DEAL_CANCEL_BOOKED
            ),
            ROLE_MO_RISK, Set.of(
                    PermissionCatalog.REF_DATA_READ,
                    PermissionCatalog.FX_DEAL_GLOBAL_READ
            ),
            ROLE_BO_OPERATOR, Set.of(
                    PermissionCatalog.REF_DATA_READ,
                    PermissionCatalog.FX_DEAL_GLOBAL_READ
            ),
            ROLE_FINANCE_VIEWER, Set.of(
                    PermissionCatalog.REF_DATA_READ,
                    PermissionCatalog.FX_DEAL_GLOBAL_READ
            ),
            ROLE_AUDITOR, Set.of(
                    PermissionCatalog.REF_DATA_READ,
                    PermissionCatalog.FX_DEAL_GLOBAL_READ,
                    PermissionCatalog.AUDIT_READ,
                    PermissionCatalog.USER_READ,
                    PermissionCatalog.ROLE_READ,
                    PermissionCatalog.SESSION_GLOBAL_READ
            ),
            ROLE_SYSTEM_ADMIN, Set.of(
                    PermissionCatalog.USER_READ,
                    PermissionCatalog.USER_CREATE,
                    PermissionCatalog.USER_UPDATE,
                    PermissionCatalog.USER_LOCK,
                    PermissionCatalog.USER_PASSWORD_RESET,
                    PermissionCatalog.USER_ROLE_ASSIGN,
                    PermissionCatalog.ROLE_READ,
                    PermissionCatalog.ROLE_CREATE,
                    PermissionCatalog.ROLE_UPDATE,
                    PermissionCatalog.ROLE_DELETE,
                    PermissionCatalog.ROLE_PERMISSION_UPDATE,
                    PermissionCatalog.AUDIT_READ,
                    PermissionCatalog.SESSION_GLOBAL_READ,
                    PermissionCatalog.SESSION_REVOKE,
                    PermissionCatalog.REF_DATA_READ,
                    PermissionCatalog.BOOK_STP_UPDATE
            )
    );

    private RoleAuthorityRegistry() {
    }

    public static Set<String> resolveAuthorities(String roleCode) {
        if (roleCode == null || roleCode.isBlank()) {
            return Set.of();
        }
        return BASELINE_ROLE_PERMISSIONS.getOrDefault(roleCode, Set.of());
    }

    public static Set<String> resolveAuthorities(Collection<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return Set.of();
        }
        Set<String> resolved = new LinkedHashSet<>();
        for (String roleCode : roleCodes) {
            resolved.addAll(BASELINE_ROLE_PERMISSIONS.getOrDefault(roleCode, Set.of()));
        }
        return Collections.unmodifiableSet(resolved);
    }
}
