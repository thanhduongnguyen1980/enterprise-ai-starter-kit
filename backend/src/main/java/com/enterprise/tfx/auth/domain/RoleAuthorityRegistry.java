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

    public static final String AUTHORITY_SESSION_ADMIN = "SESSION_ADMIN";

    private static final Map<String, Set<String>> ROLE_TO_AUTHORITIES = Map.of(
            "FO_TRADER", Set.of(
                    "REF_DATA_READ",
                    "FX_DEAL_CREATE",
                    "FX_DEAL_UPDATE",
                    "FX_DEAL_SUBMIT",
                    "FX_DEAL_CANCEL",
                    "FX_DEAL_READ"
            ),
            "FO_SUPERVISOR", Set.of(
                    "REF_DATA_READ",
                    "FX_DEAL_APPROVE",
                    "FX_DEAL_CANCEL",
                    "FX_DEAL_READ"
            ),
            "MO_RISK", Set.of(
                    "REF_DATA_READ",
                    "FX_DEAL_READ",
                    "FX_DEAL_GLOBAL_READ"
            ),
            "BO_OPERATOR", Set.of(
                    "REF_DATA_READ",
                    "FX_DEAL_READ",
                    "FX_DEAL_GLOBAL_READ"
            ),
            "FINANCE_VIEWER", Set.of(
                    "REF_DATA_READ",
                    "FX_DEAL_READ",
                    "FX_DEAL_GLOBAL_READ"
            ),
            "AUDITOR", Set.of(
                    "REF_DATA_READ",
                    "FX_DEAL_READ",
                    "FX_DEAL_GLOBAL_READ",
                    "AUDIT_READ"
            ),
            "SYSTEM_ADMIN", Set.of(
                    "REF_DATA_READ",
                    "BOOK_STP_ADMIN",
                    "AUDIT_READ",
                    AUTHORITY_SESSION_ADMIN
            )
    );

    private RoleAuthorityRegistry() {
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
