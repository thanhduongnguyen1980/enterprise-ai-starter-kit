# RBAC Security Governance & Change Workflow (`docs/security/rbac-security-governance.md`)

- **Status:** `Approved` *(Companion SSOT to [ADR-0007](../architecture/adr/ADR-0007-dynamic-rbac-permission-governance.md) & [RBAC Permission Catalog](./rbac-permission-catalog.md); `DEC-RBAC-01..05` Approved `2026-12-16`)*
- **Date:** `2026-12-16`
- **Owner:** `Banking Security Architect / Principal Software Architect`
- **State Label:** `[CURRENT — Model 1 Implemented; Model 2 Maker-Checker TARGET before Staging/Prod]`
- **Compliance Alignment:** `ISO/IEC 27001`, `NHNN Information Security & FX Controls`, `docs/security/security-baseline.md`, `docs/security/threat-model-mvp.md`.

## Table of Contents
- [1. Separation of Administrative Concerns](#1-separation-of-administrative-concerns)
- [2. Role Lifecycle Governance](#2-role-lifecycle-governance)
- [3. Role Permission Change Workflow (Model 1 & Model 2)](#3-role-permission-change-workflow)
- [4. Audit Requirements & Event Taxonomy](#4-audit-requirements--event-taxonomy)
- [5. Privileged Access Safeguards & Current Architecture Limitations](#5-privileged-access-safeguards--current-architecture-limitations)

---

## 1. Separation of Administrative Concerns

Dynamic RBAC governance strictly separates three distinct operations, each guarded by its own explicit permission, concurrency control, and audit event:

| Concern | Target Resource | Required Permission(s) | Scope of Effect | Session Revocation Impact |
|---|---|---|---|---|
| **1. Role Definition Management** | `roles` metadata (`code`, `name`, `description`, `status`) | `ROLE_CREATE`, `ROLE_UPDATE`, `ROLE_DELETE` | Creates/updates/deletes custom role shells (does **not** change granted permissions except deactivation) | None on create/rename; **bulk revoke** if a role is set to `INACTIVE` |
| **2. Role Permission Management** | `role_permissions` bindings | `ROLE_PERMISSION_UPDATE` *(+ `ROLE_CHANGE_APPROVE` if Model 2 enabled)* | Changes the effective permission set for every user assigned to that role | **Mandatory atomic bulk revocation** of all active sessions for users holding that role |
| **3. User-to-Role Assignment** | `user_roles` & `user_desks` | `USER_ROLE_ASSIGN` *(and `USER_UPDATE` for desks)* | Changes which roles/desks a single user holds | **Mandatory atomic revocation** of all active sessions for that target user |

---

## 2. Role Lifecycle Governance

### 2.1 System-Defined Roles (`is_system = TRUE`)
The 7 canonical roles seeded in `V1__init_auth_and_audit.sql` (`FO_TRADER`, `FO_SUPERVISOR`, `MO_RISK`, `BO_OPERATOR`, `FINANCE_VIEWER`, `AUDITOR`, `SYSTEM_ADMIN`) are protected by immutable system flags:
- **Deletion Prohibited:** Attempting `DELETE /api/v1/roles/{roleId}` on any `is_system = TRUE` role returns `403 SYSTEM_ROLE_PROTECTED` and writes a `DENIED` audit event.
- **Code & Status Immutability:** System role `code` cannot be renamed and `status` cannot be set to `INACTIVE`.
- **Three Permission Protection Policies (`roles.permission_policy`):**
  1. `LOCKED_CORE_ADMIN` (`SYSTEM_ADMIN`):
     - Core governance floor (`USER_READ`, `USER_ROLE_ASSIGN`, `ROLE_READ`, `ROLE_PERMISSION_UPDATE`, `AUDIT_READ`) can **never** be removed.
     - All `FX_DEAL_*` permissions can **never** be added (`SOD-02`, `SOD-03`).
  2. `LOCKED_READ_ONLY` (`AUDITOR`):
     - Only read-only permissions (`action IN ('READ', 'GLOBAL_READ')`) may ever exist on `AUDITOR`; any write/mutate/admin permission is rejected with `422 PERMISSION_SOD_VIOLATION`.
  3. `MODIFIABLE_WITH_SOD` (`FO_TRADER`, `FO_SUPERVISOR`, `MO_RISK`, `BO_OPERATOR`, `FINANCE_VIEWER`):
     - Permissions may be tuned by an authorized administrator **strictly within Permission-Level SoD** (`SOD-01..07`) and across every currently assigned user's multi-role union. *(Note: `DEC-RBAC-04` asks Compliance to confirm whether these 5 roles remain `MODIFIABLE_WITH_SOD` or become `LOCKED_TEMPLATE` requiring custom roles for any variation.)*

### 2.2 Custom Roles (`is_system = FALSE`)
- **Creation (`ROLE_CREATE`):**
  - `code`: uppercase `^[A-Z][A-Z0-9_]{2,31}$`, unique (case-insensitive), cannot use reserved prefix `SYSTEM_`.
  - `name` (`2..64` chars), `description` (`0..255` chars), mandatory audit `reason` (`3..500` chars).
  - **Deny-by-Default:** Created with **0 permissions** (initial permission assignment requires either `ROLE_PERMISSION_UPDATE` in a separate step or explicit dual-authority check if supplied during creation).
- **Modification (`ROLE_UPDATE`):**
  - May update `name`, `description`, or `status` (`ACTIVE` ↔ `INACTIVE`) with optimistic lock (`expectedVersion`) and mandatory `reason`.
  - Setting a custom role to `INACTIVE` immediately revokes active sessions of users assigned that role (and inactive roles cannot be newly assigned to users).
- **Deletion (`ROLE_DELETE`):**
  - Allowed **only** when `is_system = FALSE` **AND** `COUNT(user_roles WHERE role_id = :roleId) == 0` (checked across **all** user statuses — `ACTIVE`, `LOCKED`, `DISABLED` — under a row lock `FOR UPDATE` on `roles`).
  - If any user is still assigned to the role, deletion is rejected with `409 ROLE_IN_USE` (reporting assigned user count, zero PII).
  - Historical `audit_events` retain immutable snapshots of the deleted role's code and permissions.

### 2.3 User-to-Role Assignment Rules (`USER_ROLE_ASSIGN`)
All existing safeguards in `UserManagementService` and `UserAccessGuard` are preserved and generalized to Dynamic RBAC:
1. **No Implicit Default Role:** Every user must be explicitly assigned ≥ 1 `ACTIVE` role.
2. **Multi-Role Union Permission SoD:** Before persisting `user_roles`, the backend computes the **union of all active permissions** across all roles being assigned to the user and runs `PermissionSodPolicy.validateEffectivePermissions(roleCodes, effectivePermissions)` (`SOD-01..07`). Even if Role X and Role Y are individually valid, assigning both to the same user is rejected (`422 PERMISSION_SOD_VIOLATION`) if their combined permissions violate any SoD rule.
3. **Dynamic Desk Scope Enforcement (`SOD-07`):** If the user's effective permission union includes any `Scope = DESK` permission (`FX_DEAL_*` except `FX_DEAL_GLOBAL_READ`), the user MUST have ≥ 1 `ACTIVE` desk assigned (`422 DESK_ASSIGNMENT_REQUIRED`).
4. **Self-Demotion & Self-Lock Protection:** An administrator cannot remove `SYSTEM_ADMIN` (or strip `ROLE_PERMISSION_UPDATE` / `USER_ROLE_ASSIGN`) from their own account (`403 SELF_ROLE_DOWNGRADE_NOT_ALLOWED`).
5. **Last-Active-Admin Protection:** Serialized via `SELECT ... FOR UPDATE` on `roles(SYSTEM_ADMIN)` — at least one `ACTIVE` user holding `SYSTEM_ADMIN` must always remain (`409 LAST_ADMIN_PROTECTION`).
6. **Mandatory Reason & Optimistic Lock:** Requires `expectedVersion` (`users.version`) and non-blank `reason`; atomically revokes all active sessions of the target user.

---

## 3. Role Permission Change Workflow

### 3.1 Selected Governance Model for MVP / Active-Dev: **Model 1 — Single Administrator (`DECIDED` for MVP)**
Consistent with `OD-12` (User Management), role-permission mutations are executed directly by an authenticated administrator holding `ROLE_PERMISSION_UPDATE` (`SYSTEM_ADMIN`), gated by strict server-side invariants:

1. **Authorization Gate:** `@PreAuthorize("hasAuthority('ROLE_PERMISSION_UPDATE')")` + service-level `RoleAccessGuard.requireAuthority(...)`.
2. **Input & Version Check:** Validate non-blank `reason` (`3..500` chars), lock role row / verify `expectedVersion == role.version` (reject stale concurrent edits with `409 OPTIMISTIC_LOCK_CONFLICT`).
3. **Catalog Integrity Check:** Verify every requested `permissionCode` exists in `permissions` with `is_active = TRUE` (reject unknown/inactive codes with `422 UNKNOWN_PERMISSION_CODE`).
4. **System Role Protection Check:** Enforce `LOCKED_CORE_ADMIN` (`SYSTEM_ADMIN`) and `LOCKED_READ_ONLY` (`AUDITOR`) boundaries (`403 SYSTEM_ROLE_PROTECTED` / `422 PERMISSION_SOD_VIOLATION`).
5. **Single-Role & Affected-Users Multi-Role SoD Check:**
   - Validate the new permission set of the role itself (`SOD-01..07`).
   - Query every user currently assigned this role (together with their other roles) and verify that **no existing user's combined permission union** becomes a SoD violation (`SOD-01..07`) or lacks an `ACTIVE` desk when gaining a `DESK`-scoped permission (`SOD-07`). Reject atomically with `422 PERMISSION_SOD_VIOLATION` if any assigned user would enter an invalid state.
6. **Atomic Commit, Session Revocation & Audit (Single PostgreSQL `@Transactional`):**
   - Replace `role_permissions` rows for the role and increment `roles.version` (`saveAndFlush`).
   - Execute bulk session revocation: mark all `ACTIVE` rows in `user_sessions` for all users assigned to `roleId` as `REVOKED` with `revoke_reason = 'ROLE_PERMISSIONS_CHANGED'`, `revoked_at_utc = now`.
   - Publish `ROLE_PERMISSIONS_UPDATED` (`outcome = SUCCESS`) to `audit_events` inside the **same transaction** containing: `roleCode`, `beforePermissions` (sorted), `afterPermissions` (sorted), `addedPermissions`, `removedPermissions`, `reason`, `affectedUsersCount`, `revokedSessionsCount`.
7. **Denied-Attempt Auditing:** Every `403`/`409`/`422` rejection publishes a `ROLE_MUTATION_DENIED` (`outcome = DENIED`) audit event via `Propagation.REQUIRES_NEW` so denied privilege-escalation attempts persist even when the main transaction rolls back.

### 3.2 Evaluated Alternative & Production Upgrade Specification: **Model 2 — 4-Eyes Maker-Checker (`PENDING HUMAN APPROVAL` for Production)**

#### Security Implications vs Operational Complexity Comparison
- **Model 1 Security Ceiling:** Even with Permission-Level SoD and immutable audit logs, a single compromised `SYSTEM_ADMIN` account could grant a non-locked role additional operational permissions (e.g., adding `FX_DEAL_CANCEL_BOOKED` to a custom role) without a second pair of eyes.
- **Model 2 Security Benefit:** Eliminates unilateral privilege tampering by requiring two independent administrators (`maker != checker`) before any `role_permissions` mutation takes effect — matching `ADR-0003` (FX 4-eyes) and strict ISO/IEC 27001 / NHNN Production audit expectations.
- **Model 2 Operational Cost:** Requires maintaining ≥ 2 active administrators at all times (breaks single-admin local dev/UAT bootstrapping), adds proposal queue UI/API, expiry housekeeping, and concurrency reconciliation.

#### Full Target Specification If Model 2 Is Activated Before Production
If Compliance approves activating Model 2 (`DEC-RBAC-05`), the existing `UserManagementService` single-step audit mechanism is **insufficient**; the system MUST implement a dedicated `role_change_proposals` aggregate with these exact rules:

1. **Proposal Lifecycle & Statuses:**
   - `PENDING_APPROVAL` → `APPROVED` (effective immediately upon approval commit)
   - `PENDING_APPROVAL` → `REJECTED` (by Checker with mandatory rejection reason)
   - `PENDING_APPROVAL` → `CANCELLED` (by original Maker before review)
   - `PENDING_APPROVAL` → `EXPIRED` (automatically after configurable TTL, default 24 hours, checked on read/approve and cleanup job)
   - Terminal states (`APPROVED`, `REJECTED`, `CANCELLED`, `EXPIRED`) are strictly immutable.
2. **Pending vs Effective Permissions Isolation:**
   - Creating a proposal writes ONLY to `role_change_proposals` (storing `target_role_id`, `base_role_version`, `proposed_permissions_json`, `proposal_reason`, `proposed_by`, `proposed_at_utc`, `expires_at_utc`).
   - `role_permissions` (runtime effective permissions) is **NEVER modified** until the proposal transitions to `APPROVED`.
3. **Protection Against Self-Approval (Dual Layer):**
   - **Application Service:** `if (proposal.getProposedBy().equals(currentUser.userId())) throw MakerCheckerViolationException(...)` (`403 MAKER_CHECKER_VIOLATION`).
   - **PostgreSQL Constraint:** `CHECK (reviewed_by IS NULL OR reviewed_by <> proposed_by)` — identical defense-in-depth pattern to `ADR-0003`.
4. **Approval / Rejection Rules:**
   - Checker MUST hold `ROLE_CHANGE_APPROVE` (active only when Model 2 is enabled) and MUST be `ACTIVE`.
   - Approval re-runs **all** Permission-Level SoD, system-role protection, and affected-users union checks at approval time (state may have changed since proposal creation).
   - Rejection requires a mandatory non-blank `reviewReason` (`3..500` chars).
5. **Concurrent Modification Handling:**
   - Partial unique index enforces **at most one `PENDING_APPROVAL` proposal per `target_role_id`**: `CREATE UNIQUE INDEX uq_role_proposals_one_pending ON role_change_proposals (target_role_id) WHERE status = 'PENDING_APPROVAL'`.
   - At approval time, `roles` row is locked (`SELECT ... FOR UPDATE`) and `proposal.base_role_version == role.version` is verified; if mismatched, approval fails with `409 STALE_PROPOSAL_VERSION` and proposal must be re-submitted.
6. **Handling of Revoked, Locked, or Disabled Administrators:**
   - **If Maker is locked/disabled or loses `ROLE_PERMISSION_UPDATE` while proposal is pending:** Checker approval is **blocked** (`409 MAKER_NO_LONGER_AUTHORIZED`) and the proposal must be rejected/cancelled so a terminated/compromised admin's queued change cannot be accidentally approved.
   - **If Checker is locked/disabled:** Blocked immediately by `SessionStatusChecker` (`users.status = ACTIVE`) + `ROLE_CHANGE_APPROVE` check.
7. **Model 2 Audit Event Chain:**
   - `ROLE_CHANGE_PROPOSED` (actor = Maker; records `proposalId`, `beforePermissions`, `proposedPermissions`, `reason`)
   - `ROLE_CHANGE_APPROVED` (actor = Checker; records `proposalId`, `makerId`, `beforePermissions`, `afterPermissions`, `reviewReason`, `revokedSessionsCount` — committed atomically with `role_permissions` update & bulk session revocation)
   - `ROLE_CHANGE_REJECTED` / `ROLE_CHANGE_CANCELLED` / `ROLE_CHANGE_EXPIRED`
   - `ROLE_CHANGE_APPROVAL_DENIED` (`REQUIRES_NEW` for self-approval or SoD failure)

---

## 4. Audit Requirements & Event Taxonomy

All RBAC events write to existing append-only `audit_events` (`V1`, protected by `trg_audit_events_immutable`) via `AuditEventPublisher` and pass through `MaskingUtils.sanitizeAuditMetadata(...)`:

| Action Code | Resource Type | Outcome(s) | Mandatory `redacted_diff` Fields |
|---|---|---|---|
| `ROLE_CREATED` | `ROLE` | `SUCCESS` | `roleCode`, `name`, `isSystem=false`, `reason` |
| `ROLE_UPDATED` | `ROLE` | `SUCCESS` | `roleCode`, `before{name,description,status}`, `after{name,description,status}`, `reason`, `revokedSessionsCount` |
| `ROLE_DELETED` | `ROLE` | `SUCCESS` | `roleCode`, `deletedPermissions[]`, `reason` |
| `ROLE_PERMISSIONS_UPDATED` | `ROLE` | `SUCCESS` | `roleCode`, `beforePermissions[]`, `afterPermissions[]`, `addedPermissions[]`, `removedPermissions[]`, `reason`, `affectedUsersCount`, `revokedSessionsCount` |
| `ROLE_MUTATION_DENIED` | `ROLE` | `DENIED` | `roleCode`, `attemptedAction`, `denialCode` (e.g. `PERMISSION_SOD_VIOLATION`, `SYSTEM_ROLE_PROTECTED`, `ROLE_IN_USE`), `attemptedPermissions[]` |
| `USER_ROLES_UPDATED` *(Existing)* | `USER` | `SUCCESS` | `before{roles,authorities,deskCodes}`, `after{roles,authorities,deskCodes}`, `reason`, `revokedSessionsCount` |

---

## 5. Privileged Access Safeguards & Current Architecture Limitations

### Mandatory Runtime Safeguards
1. **Zero Stale-Privilege Window:** Because Access JWTs carry `authorities` for up to 15 minutes (`ADR-0002`), every role-permission change, role deactivation, or user-role change MUST atomically revoke affected `user_sessions`. `JwtAuthenticationFilter` checks `SessionStatusChecker.isSessionActive(sid)` on every authenticated request, forcing immediate `401 AUTH_TOKEN_EXPIRED` and fresh login with updated DB permissions.
2. **Startup Permission Catalog Verification:** On application startup, a backend integrity check verifies that every permission code referenced in `@PreAuthorize` / canonical enum exists in the `permissions` table (fail-fast misconfiguration detection).
3. **Server-Side Only Truth:** Frontend `hasAuthority(...)` hides controls for UX only; every API controller enforces `@PreAuthorize` AND every `application/` service enforces domain/scope guards (`RoleAccessGuard`, `UserAccessGuard`, `DeskScopeGuard`).
4. **No Privilege Escalation via Custom Roles:** Administrators cannot invent permission codes via API; they can only select from active rows in `permissions`, bounded by `PermissionSodPolicy`.

### Explicit Limitations of Current Architecture (`[CURRENT]` — Must Be Resolved Before Production)
1. **Single-Admin Trust Ceiling (Model 1):** Cannot enforce 4-eyes approval on RBAC changes until Model 2 is implemented (`DEC-RBAC-05`).
2. **Least-Privilege DB Runtime Role (`DEC-03` / `OD-14`):** `application.yml` requires `${TFX_DB_URL}`, `${TFX_DB_USERNAME}`, `${TFX_DB_PASSWORD}` with zero fallback to `neondb_owner`. `V8` + `V9` + `V12` enforce least-privilege grants for `tfx_app` (including immutable append-only triggers on `audit_events`, `trade_events`, and `limit_breach_events`). Live Neon verification of `tfx_app` remains required before Staging/Prod.
3. **JWT Signing Key Fail-Fast (`RSK-02`):** `application.yml` defaults `allow-ephemeral-keys: false` so Staging/Production fail fast if `TFX_JWT_*_KEY_PEM` is unset; ephemeral RSA keypairs are allowed only in `local`/`test` profiles.
4. **Real-PostgreSQL Integration Tests (`RSK-01`):** `testcontainers` PostgreSQL (`1.21.1`) is available in `backend/pom.xml` (`test` scope) and executes when Docker is available (`@Testcontainers(disabledWithoutDocker = true)`).
5. **Distributed Cache / Multi-Service Extraction Note:** In the current Modular Monolith, `SessionStatusChecker` runs in-process against PostgreSQL on every request, guaranteeing zero stale JWT permissions after revocation. If a future wave extracts a separate microservice without shared `user_sessions` DB access, an event-driven session revocation cache or shorter JWT TTL + introspection endpoint will be required.
