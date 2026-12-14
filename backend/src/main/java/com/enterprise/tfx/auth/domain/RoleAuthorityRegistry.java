package com.enterprise.tfx.auth.domain;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Deterministic mapping from MVP RBAC role codes to fine-grained authorities,
 * preserving Segregation of Duties (SoD) defined in docs/domain/fx-spot-brd.md.
 */
public final class RoleAuthorityRegistry {

    public static final String ROLE_FO_TRADER = "FO_TRADER";
    public static final String ROLE_FO_SUPERVISOR = "FO_SUPERVISOR";
    public static final String ROLE_MO_RISK = "MO_RISK";
    public static final String ROLE_BO_OPERATOR = "BO_OPERATOR";
    public static final String ROLE_FINANCE_VIEWER = "FINANCE_VIEWER";
    public static final String ROLE_AUDITOR = "AUDITOR";
    public static final String ROLE_SYSTEM_ADMIN = "SYSTEM_ADMIN";

    public static final String AUTHORITY_SESSION_ADMIN = "SESSION_ADMIN";
    public static final String AUTHORITY_USER_READ = "USER_READ";
    public static final String AUTHORITY_USER_ADMIN = "USER_ADMIN";
    public static final String AUTHORITY_AUDIT_READ = "AUDIT_READ";

    private static final Map<String, Set<String>> ROLE_TO_AUTHORITIES = Map.of(
            ROLE_FO_TRADER, Set.of(
                    "REF_DATA_READ",
                    "FX_DEAL_CREATE",
                    "FX_DEAL_UPDATE",
                    "FX_DEAL_SUBMIT",
                    "FX_DEAL_CANCEL",
                    "FX_DEAL_READ"
            ),
            ROLE_FO_SUPERVISOR, Set.of(
                    "REF_DATA_READ",
                    "FX_DEAL_APPROVE",
                    "FX_DEAL_CANCEL",
                    "FX_DEAL_READ"
            ),
            ROLE_MO_RISK, Set.of(
                    "REF_DATA_READ",
                    "FX_DEAL_READ",
                    "FX_DEAL_GLOBAL_READ"
            ),
            ROLE_BO_OPERATOR, Set.of(
                    "REF_DATA_READ",
                    "FX_DEAL_READ",
                    "FX_DEAL_GLOBAL_READ"
            ),
            ROLE_FINANCE_VIEWER, Set.of(
                    "REF_DATA_READ",
                    "FX_DEAL_READ",
                    "FX_DEAL_GLOBAL_READ"
            ),
            ROLE_AUDITOR, Set.of(
                    "REF_DATA_READ",
                    "FX_DEAL_READ",
                    "FX_DEAL_GLOBAL_READ",
                    AUTHORITY_AUDIT_READ,
                    AUTHORITY_USER_READ
            ),
            ROLE_SYSTEM_ADMIN, Set.of(
                    "REF_DATA_READ",
                    "BOOK_STP_ADMIN",
                    AUTHORITY_AUDIT_READ,
                    AUTHORITY_SESSION_ADMIN,
                    AUTHORITY_USER_READ,
                    AUTHORITY_USER_ADMIN
            )
    );

    private RoleAuthorityRegistry() {
    }

    public static Set<String> resolveAuthorities(String roleCode) {
        if (roleCode == null || roleCode.isBlank()) {
            return Set.of();
        }
        return ROLE_TO_AUTHORITIES.getOrDefault(roleCode, Set.of());
    }

    public static Set<String> resolveAuthorities(Collection<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return Set.of();
        }
        Set<String> resolved = new LinkedHashSet<>();
        for (String roleCode : roleCodes) {
            resolved.addAll(ROLE_TO_AUTHORITIES.getOrDefault(roleCode, Set.of()));
        }
        return Collections.unmodifiableSet(resolved);
    }
}
