package com.enterprise.tfx.auth.domain;

import java.util.Set;

/**
 * Canonical code-anchored RBAC Permission Catalog (ADR-0007 / docs/security/rbac-permission-catalog.md).
 * Contains all 27 standardized permission codes and SoD grouping sets.
 */
public final class PermissionCatalog {

    // USER
    public static final String USER_READ = "USER_READ";
    public static final String USER_CREATE = "USER_CREATE";
    public static final String USER_UPDATE = "USER_UPDATE";
    public static final String USER_LOCK = "USER_LOCK";
    public static final String USER_PASSWORD_RESET = "USER_PASSWORD_RESET";
    public static final String USER_ROLE_ASSIGN = "USER_ROLE_ASSIGN";

    // ROLE
    public static final String ROLE_READ = "ROLE_READ";
    public static final String ROLE_CREATE = "ROLE_CREATE";
    public static final String ROLE_UPDATE = "ROLE_UPDATE";
    public static final String ROLE_DELETE = "ROLE_DELETE";
    public static final String ROLE_PERMISSION_UPDATE = "ROLE_PERMISSION_UPDATE";
    public static final String ROLE_CHANGE_APPROVE = "ROLE_CHANGE_APPROVE"; // Reserved inactive under Model 1

    // AUDIT
    public static final String AUDIT_READ = "AUDIT_READ";

    // SESSION
    public static final String SESSION_GLOBAL_READ = "SESSION_GLOBAL_READ";
    public static final String SESSION_REVOKE = "SESSION_REVOKE";

    // REF_DATA & BOOK_STP
    public static final String REF_DATA_READ = "REF_DATA_READ";
    public static final String REF_DATA_CREATE = "REF_DATA_CREATE";
    public static final String REF_DATA_UPDATE = "REF_DATA_UPDATE";
    public static final String BOOK_STP_UPDATE = "BOOK_STP_UPDATE";

    // FX_DEAL
    public static final String FX_DEAL_READ = "FX_DEAL_READ";
    public static final String FX_DEAL_GLOBAL_READ = "FX_DEAL_GLOBAL_READ";
    public static final String FX_DEAL_CREATE = "FX_DEAL_CREATE";
    public static final String FX_DEAL_UPDATE = "FX_DEAL_UPDATE";
    public static final String FX_DEAL_SUBMIT = "FX_DEAL_SUBMIT";
    public static final String FX_DEAL_APPROVE = "FX_DEAL_APPROVE";
    public static final String FX_DEAL_CANCEL = "FX_DEAL_CANCEL";
    public static final String FX_DEAL_CANCEL_BOOKED = "FX_DEAL_CANCEL_BOOKED";

    // LIMIT (Wave 2B Counterparty Credit Limit Management)
    public static final String LIMIT_READ = "LIMIT_READ";
    public static final String LIMIT_UPDATE = "LIMIT_UPDATE";

    /** All 28 active permissions required in the database catalog under Model 1 (Phases 1-3 + Wave 2B). */
    public static final Set<String> ACTIVE_MVP_PERMISSIONS = Set.of(
            USER_READ, USER_CREATE, USER_UPDATE, USER_LOCK, USER_PASSWORD_RESET, USER_ROLE_ASSIGN,
            ROLE_READ, ROLE_CREATE, ROLE_UPDATE, ROLE_DELETE, ROLE_PERMISSION_UPDATE,
            AUDIT_READ,
            SESSION_GLOBAL_READ, SESSION_REVOKE,
            REF_DATA_READ, REF_DATA_CREATE, REF_DATA_UPDATE, BOOK_STP_UPDATE,
            FX_DEAL_READ, FX_DEAL_GLOBAL_READ, FX_DEAL_CREATE, FX_DEAL_UPDATE,
            FX_DEAL_SUBMIT, FX_DEAL_APPROVE, FX_DEAL_CANCEL, FX_DEAL_CANCEL_BOOKED,
            LIMIT_READ, LIMIT_UPDATE
    );

    /** Non-removable governance floor on SYSTEM_ADMIN (LOCKED_CORE_ADMIN) preventing administrative lockout. */
    public static final Set<String> SYSTEM_ADMIN_REQUIRED_FLOOR = Set.of(
            USER_READ, USER_ROLE_ASSIGN, ROLE_READ, ROLE_PERMISSION_UPDATE, AUDIT_READ
    );

    /** SOD-01 Set A: FX Maker permissions. */
    public static final Set<String> FX_DEAL_MAKER = Set.of(
            FX_DEAL_CREATE, FX_DEAL_UPDATE, FX_DEAL_SUBMIT
    );

    /** SOD-01 Set B: FX Checker permissions. */
    public static final Set<String> FX_DEAL_CHECKER = Set.of(
            FX_DEAL_APPROVE, FX_DEAL_CANCEL_BOOKED
    );

    /** SOD-02 Set A: IAM / RBAC / Session write privileges. */
    public static final Set<String> IAM_ADMIN_WRITES = Set.of(
            USER_CREATE, USER_UPDATE, USER_LOCK, USER_PASSWORD_RESET, USER_ROLE_ASSIGN,
            ROLE_CREATE, ROLE_UPDATE, ROLE_DELETE, ROLE_PERMISSION_UPDATE,
            SESSION_REVOKE
    );

    /** SOD-02 Set B: All FX Deal permissions (read & write). */
    public static final Set<String> FX_DEAL_ALL = Set.of(
            FX_DEAL_READ, FX_DEAL_GLOBAL_READ, FX_DEAL_CREATE, FX_DEAL_UPDATE,
            FX_DEAL_SUBMIT, FX_DEAL_APPROVE, FX_DEAL_CANCEL, FX_DEAL_CANCEL_BOOKED
    );

    /** SOD-03 Set B: FX Execution permissions. */
    public static final Set<String> FX_DEAL_EXECUTION = Set.of(
            FX_DEAL_CREATE, FX_DEAL_UPDATE, FX_DEAL_SUBMIT,
            FX_DEAL_APPROVE, FX_DEAL_CANCEL, FX_DEAL_CANCEL_BOOKED
    );

    /** SOD-05 Set A: Front Office writer/supervisor permissions (strictly Desk-scoped). */
    public static final Set<String> FX_DEAL_FO_WRITERS = Set.of(
            FX_DEAL_CREATE, FX_DEAL_UPDATE, FX_DEAL_SUBMIT, FX_DEAL_APPROVE, FX_DEAL_CANCEL_BOOKED
    );

    /** SOD-06 Set A: Reference data mutation permissions. */
    public static final Set<String> REF_DATA_WRITES = Set.of(
            REF_DATA_CREATE, REF_DATA_UPDATE
    );

    /** SOD-06 Set B: FX capture/approval permissions conflicting with RefData mutation. */
    public static final Set<String> FX_DEAL_TRADE_CONTROLS = Set.of(
            FX_DEAL_CREATE, FX_DEAL_UPDATE, FX_DEAL_SUBMIT, FX_DEAL_APPROVE
    );

    /** SOD-04 Set B: All write/mutate/admin permissions prohibited on AUDITOR or Auditor Oversight profiles. */
    public static final Set<String> ALL_WRITE_PERMISSIONS = Set.of(
            USER_CREATE, USER_UPDATE, USER_LOCK, USER_PASSWORD_RESET, USER_ROLE_ASSIGN,
            ROLE_CREATE, ROLE_UPDATE, ROLE_DELETE, ROLE_PERMISSION_UPDATE, ROLE_CHANGE_APPROVE,
            SESSION_REVOKE,
            REF_DATA_CREATE, REF_DATA_UPDATE, BOOK_STP_UPDATE,
            FX_DEAL_CREATE, FX_DEAL_UPDATE, FX_DEAL_SUBMIT, FX_DEAL_APPROVE, FX_DEAL_CANCEL, FX_DEAL_CANCEL_BOOKED,
            LIMIT_UPDATE
    );

    /** SOD-07: Permissions requiring at least one ACTIVE desk assignment on the user. */
    public static final Set<String> DESK_SCOPED_PERMISSIONS = Set.of(
            FX_DEAL_READ, FX_DEAL_CREATE, FX_DEAL_UPDATE, FX_DEAL_SUBMIT,
            FX_DEAL_APPROVE, FX_DEAL_CANCEL, FX_DEAL_CANCEL_BOOKED
    );

    private PermissionCatalog() {
    }
}
