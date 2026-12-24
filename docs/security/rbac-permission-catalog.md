# Standardized RBAC Permission Catalog (`docs/security/rbac-permission-catalog.md`)

- **Status:** `Approved` *(Companion SSOT to [ADR-0007](../architecture/adr/ADR-0007-dynamic-rbac-permission-governance.md); `DEC-RBAC-01..05` Approved `2026-12-16`)*
- **Date:** `2026-12-16`
- **Owner:** `Banking Security Architect / Principal Software Architect`
- **State Label:** `[CURRENT — 28 Active Permissions (V3 + V13); ROLE_CHANGE_APPROVE Reserved Inactive]`
- **Compliance Alignment:** `ISO/IEC 27001`, `NHNN Information Security & FX Controls`, `docs/security/security-baseline.md`, `docs/domain/fx-spot-brd.md`.

## Table of Contents
- [1. Resource Groups](#1-resource-groups)
- [2. Permission Design Analysis](#2-permission-design-analysis-required-architectural-rationales)
- [3. Standardized Permission Catalog](#3-standardized-permission-catalog-proposed)
- [4. Permission-Level Separation of Duties (SoD) Rules](#4-permission-level-separation-of-duties-sod-rules)
- [5. Default Role-to-Permission Matrix](#5-default-role-to-permission-matrix-verified-against-all-sod-rules)
- [6. Relational Model Summary](#6-relational-model-summary-proposed--design-reference-only)

---

## 1. Resource Groups

The permission catalog is anchored to seven canonical TFX business and security resource domains. Permission codes are **system-defined, immutable, uppercase `SNAKE_CASE`** identifiers (`<RESOURCE>_<ACTION>` or `<RESOURCE>_<QUALIFIED_ACTION>`) seeded via Flyway and referenced directly by server-side `@PreAuthorize` / service guards.

| Resource | Owning Module | Description | Delivery Phase |
|---|---|---|---|
| `USER` | `auth` | Administrative user directory, profile lifecycle, account lock/unlock, password reset, and user-to-role/desk assignment | Phase 1 (`[CURRENT]`) |
| `ROLE` | `auth` | Role definition lifecycle (custom roles) and role-to-permission matrix configuration | Dynamic RBAC (`[PROPOSED]`) |
| `AUDIT` | `audit` | Immutable append-only security and business audit trail (`audit_events`) | Phase 1 (`[CURRENT]`) |
| `SESSION` | `auth` | Cross-user active session inspection and administrative session revocation (self-session management requires only `isAuthenticated()`) | Phase 1 (`[CURRENT]`) |
| `REF_DATA` | `referencedata` *(Phase 2)* | Master reference data: currencies, currency pairs, trading books, counterparties, holiday calendars | Phase 2 (`[TARGET]`) |
| `BOOK_STP` | `referencedata` *(Phase 2)* | Book-level Straight-Through Processing (STP) enablement and maximum VND threshold configuration (`ADR-0003`) | Phase 2 (`[TARGET]`) |
| `FX_DEAL` | `fxdeal` *(Phase 3)* | FX Spot deal capture, edit, submit, 4-eyes approve/reject, cancel, blotter search, and contractual cashflows | Phase 3 (`[CURRENT]`) |
| `LIMIT` | `limit` *(Wave 2B)* | Counterparty credit limit tiers, live utilization inspection, and immutable breach audit trail (`LIMIT_READ`, `LIMIT_UPDATE` via `V13`) | Wave 2B (`[CURRENT]`) |

---

## 2. Permission Design Analysis (Required Architectural Rationales)

### 2.1 Resource × Action Feasibility Matrix (Included vs Explicitly Excluded)
Not every Resource × Action pair is valid or safe in a banking system. The table below determines which combinations are needed and which are **intentionally prohibited**:

| Resource | `READ` | `GLOBAL_READ` | `CREATE` | `UPDATE` | `DELETE` / `CANCEL` | `APPROVE` | `ADMIN` / Specialized |
|---|---|---|---|---|---|---|---|
| **`USER`** | `USER_READ` | *(Not needed — User Directory is already org-wide)* | `USER_CREATE` | `USER_UPDATE` | **PROHIBITED** *(no hard delete; lifecycle uses `USER_LOCK`)* | *(N/A under Model 1)* | Decomposed into `USER_LOCK`, `USER_PASSWORD_RESET`, `USER_ROLE_ASSIGN` *(replaces coarse `USER_ADMIN`)* |
| **`ROLE`** | `ROLE_READ` | *(Not needed — Role Catalog is org-wide)* | `ROLE_CREATE` | `ROLE_UPDATE` | `ROLE_DELETE` *(custom unused roles only)* | `ROLE_CHANGE_APPROVE` *(Reserved — inactive until Model 2 Maker-Checker is enabled)* | `ROLE_PERMISSION_UPDATE` *(explicitly separated from role metadata rename)* |
| **`AUDIT`** | `AUDIT_READ` | *(Covered by `AUDIT_READ`)* | **PROHIBITED** *(system-written only)* | **PROHIBITED** *(DB trigger immutable)* | **PROHIBITED** *(DB trigger immutable)* | **PROHIBITED** | **PROHIBITED** |
| **`SESSION`** | *(Self sessions = `isAuthenticated()`; admin cross-user = `SESSION_GLOBAL_READ`)* | `SESSION_GLOBAL_READ` | **PROHIBITED** *(created only by login/refresh)* | **PROHIBITED** | `SESSION_REVOKE` *(revoke another user's session; replaces `SESSION_ADMIN`)* | **PROHIBITED** | *(Decomposed — no coarse `SESSION_ADMIN`)* |
| **`REF_DATA`** | `REF_DATA_READ` | *(Covered by `REF_DATA_READ` — books scoped by desk when FO; master tables org-wide)* | `REF_DATA_CREATE` *(Phase 2+)* | `REF_DATA_UPDATE` *(Phase 2+; includes deactivate)* | **PROHIBITED** *(master data deactivated, never hard-deleted due to deal/audit FK references)* | *(Reserved for Wave 2+ RefData 4-eyes if required)* | *(No coarse `ADMIN`)* |
| **`BOOK_STP`** | *(Covered by `REF_DATA_READ` on `/books`)* | *(Not needed)* | **PROHIBITED** *(STP config is attribute of Book)* | `BOOK_STP_UPDATE` *(replaces `BOOK_STP_ADMIN`)* | **PROHIBITED** | *(Optional future 4-eyes)* | *(Decomposed into `BOOK_STP_UPDATE`)* |
| **`FX_DEAL`** | `FX_DEAL_READ` *(Desk-scoped)* | `FX_DEAL_GLOBAL_READ` *(Cross-desk)* | `FX_DEAL_CREATE` | `FX_DEAL_UPDATE` *(DRAFT only)* | `FX_DEAL_CANCEL` *(pre-booked)* & `FX_DEAL_CANCEL_BOOKED` *(post-booked)*; **`DELETE` PROHIBITED** | `FX_DEAL_APPROVE` *(covers Approve & Reject under 4-eyes)* | `FX_DEAL_SUBMIT` *(distinct Maker transition from DRAFT -> PENDING_APPROVAL/STP)* |
| **`LIMIT`** | `LIMIT_READ` *(Limits, utilizations & breach events)* | *(Covered by `LIMIT_READ` — org-wide risk view)* | *(Covered by `LIMIT_UPDATE` — `POST /api/v1/limits`)* | `LIMIT_UPDATE` *(`MO_RISK` only; deactivate instead of hard-delete)* | **PROHIBITED** *(limits deactivated via `status=INACTIVE`; breach events immutable)* | *(Future override workflow)* | *(Decomposed — no coarse `ADMIN`)* |

### 2.2 Redundant & Overlapping Permissions Eliminated
- **`USER_ADMIN` (Legacy Phase 1):** Previously overlapped user creation, profile editing, desk assignment, role assignment, locking/unlocking, and password resets. Decomposed into 5 explicit permissions so Helpdesk (`USER_PASSWORD_RESET`) or User Onboarding (`USER_CREATE`, `USER_UPDATE`) never automatically gains privilege-escalation power (`USER_ROLE_ASSIGN`).
- **`SESSION_ADMIN` + `USER_READ` overlap:** Currently `UserSessionService.listActiveSessionsForUser` checks `USER_READ` while `revokeSession` checks `SESSION_ADMIN`. Standardizing `SESSION_GLOBAL_READ` + `SESSION_REVOKE` aligns both operations under `SESSION` cleanly (with `AUDITOR` receiving `SESSION_GLOBAL_READ` for compliance inspection without `SESSION_REVOKE`).
- **`BOOK_STP_ADMIN` vs `BOOK_STP_UPDATE`:** Only one mutation endpoint exists (`PUT /api/v1/reference-data/books/{bookId}/stp-config`). Renaming/aliasing to `BOOK_STP_UPDATE` removes ambiguous `*_ADMIN` naming while keeping identical `ADR-0003` isolation.
- **`USER_GLOBAL_READ` / `AUDIT_GLOBAL_READ` / `ROLE_GLOBAL_READ`:** Omitted as redundant because Users, Roles, and Audit Logs are not desk-partitioned in MVP (`USER_READ`, `ROLE_READ`, `AUDIT_READ` already operate across the organization).

### 2.3 Resource-Level Operational Permissions vs Administrative Privileges
- **Operational Business Permissions:** `REF_DATA_READ`, `FX_DEAL_READ`, `FX_DEAL_GLOBAL_READ`, `FX_DEAL_CREATE`, `FX_DEAL_UPDATE`, `FX_DEAL_SUBMIT`, `FX_DEAL_APPROVE`, `FX_DEAL_CANCEL`, `FX_DEAL_CANCEL_BOOKED`. Govern revenue-generating treasury workflows and risk/finance reporting.
- **Security & Control Administrative Privileges:** `USER_*`, `ROLE_*`, `SESSION_GLOBAL_READ`, `SESSION_REVOKE`, `BOOK_STP_UPDATE`, `REF_DATA_CREATE`, `REF_DATA_UPDATE`. Govern identity, entitlements, session termination, and risk-control thresholds.
- **Audit / Oversight Permissions:** `AUDIT_READ`, `USER_READ`, `ROLE_READ`, `SESSION_GLOBAL_READ`, `FX_DEAL_GLOBAL_READ`, `REF_DATA_READ`. Strictly read-only inspection rights.

### 2.4 Semantics of `READ` vs `GLOBAL_READ`
- **`READ` (Scoped Read):** Grants read access constrained to the caller's authorized isolation boundary (Anti-IDOR). Specifically, `FX_DEAL_READ` restricts `FO_TRADER` and `FO_SUPERVISOR` strictly to deals where `deal.desk_id IN currentUser.deskIds()`. For non-desk-scoped catalogs (`USER_READ`, `ROLE_READ`, `AUDIT_READ`, `REF_DATA_READ`), `READ` is the sole read permission.
- **`GLOBAL_READ` (Cross-Boundary Read):** Explicitly bypasses Desk-level or Self-level isolation for read-only oversight roles:
  - `FX_DEAL_GLOBAL_READ`: Permits reading FX deals across **all** desks (`MO_RISK`, `BO_OPERATOR`, `FINANCE_VIEWER`, `AUDITOR`). **Must NEVER be granted to Front Office trading roles (`FO_TRADER`, `FO_SUPERVISOR`) by default**, as doing so weakens Desk Anti-IDOR (`BR-IDOR-01`).
  - `SESSION_GLOBAL_READ`: Permits inspecting active sessions belonging to **other users** (distinct from `/api/v1/auth/sessions` which any authenticated user can call for their own sessions).

### 2.5 Semantics of `DELETE` vs `CANCEL`
- **`DELETE` (Structural Removal):** Restricted strictly to non-financial, unreferenced configuration objects — specifically `ROLE_DELETE` for **custom roles with zero user assignments**. Financial deals, users, sessions, reference data, and audit events are **NEVER hard-deleted** (`ISO/IEC 27001` & NHNN record retention).
- **`CANCEL` (Controlled Financial State Transition):** Preserves the record immutably in PostgreSQL while transitioning lifecycle state (`-> CANCELLED`) with mandatory reason and audit trail:
  - `FX_DEAL_CANCEL`: Cancels a `DRAFT` or `PENDING_APPROVAL` deal within the caller's Desk (Maker or Supervisor).
  - `FX_DEAL_CANCEL_BOOKED`: Cancels an already `BOOKED` deal and marks its 2 `contractual_cashflows` as `CANCELLED` (`FO_SUPERVISOR` in same Desk with mandatory reason, per `fx-spot-brd.md` L32 & `OD-07`). Separating `FX_DEAL_CANCEL_BOOKED` resolves the Phase 1 ambiguity where `FO_TRADER` held the same `FX_DEAL_CANCEL` token as `FO_SUPERVISOR`.

### 2.6 Relationship Between `APPROVE` and Segregation of Duties (SoD)
- **Static Permission-Level SoD:** No single role AND no single user (across the union of all assigned roles) may hold `FX_DEAL_APPROVE` together with any FX Maker permission (`FX_DEAL_CREATE`, `FX_DEAL_UPDATE`, `FX_DEAL_SUBMIT`).
- **Dynamic Object-Level SoD (Defense in Depth):** Even if a Checker holds `FX_DEAL_APPROVE`, `fxdeal/` enforces `deal.created_by != currentUser.userId()` at both the application service and PostgreSQL `CHECK` constraint (`ADR-0003`), plus same-Desk verification (`deal.desk_id IN currentUser.deskIds()`).
- **Future RBAC Maker-Checker (`ROLE_CHANGE_APPROVE`):** Reserved for Model 2 activation; if activated, `ROLE_CHANGE_APPROVE` enforces `proposal.proposed_by != currentUser.userId()` at service + DB `CHECK` constraint levels.

### 2.7 Decomposition of `ADMIN` Privileges & Backward Compatibility Mapping
Coarse `*_ADMIN` permissions are **eliminated from the target catalog** in favor of explicit action permissions:

| Legacy Phase 1 Code (`[CURRENT]`) | Target Standardized Permission(s) (`[PROPOSED]`) | Transition Gate (`DEC-RBAC-02`) |
|---|---|---|
| `USER_ADMIN` | `USER_CREATE`, `USER_UPDATE`, `USER_LOCK`, `USER_PASSWORD_RESET`, `USER_ROLE_ASSIGN` | Clean cutover in Dynamic RBAC PR (Recommended) OR transitional dual-check (`PENDING HUMAN APPROVAL`) |
| `SESSION_ADMIN` | `SESSION_GLOBAL_READ`, `SESSION_REVOKE` | Clean cutover in Dynamic RBAC PR (`PENDING HUMAN APPROVAL`) |
| `BOOK_STP_ADMIN` | `BOOK_STP_UPDATE` | Clean cutover (requires minor `ADR-0003` / `tfx-v1.yaml` wording sync; `PENDING HUMAN APPROVAL`) |

### 2.8 Permissions Never Granted by Default & Least-Privilege / Deny-by-Default Principles
- **Deny-by-Default:** Every new custom role starts with **0 permissions**. Every new API endpoint requires an explicit `@PreAuthorize("hasAuthority('<CODE>')")` unless explicitly registered in `PublicEndpoints` or self-service `isAuthenticated()`.
- **Never Granted to Custom Roles by Default:** All `Sensitive = Yes` permissions below require deliberate administrative grant, pass Permission-Level SoD validation, and produce an audited diff with mandatory `reason`.
- **Never Granted to `SYSTEM_ADMIN`:** `FX_DEAL_CREATE`, `FX_DEAL_UPDATE`, `FX_DEAL_SUBMIT`, `FX_DEAL_APPROVE`, `FX_DEAL_CANCEL`, `FX_DEAL_CANCEL_BOOKED`, `FX_DEAL_READ`, `FX_DEAL_GLOBAL_READ` — `SYSTEM_ADMIN` must **never** participate in or inspect live FX trading flows (`BR-SOD-01` & `RoleSodPolicy`).
- **Reserved Inactive Permissions:** `ROLE_CHANGE_APPROVE` is seeded `is_active = FALSE` under Model 1 so it cannot be granted until Model 2 (Maker-Checker) is explicitly approved and enabled.

---

## 3. Standardized Permission Catalog (`[PROPOSED]`)

| Permission Code | Resource | Action | Description | Scope | Sensitive | Default Assignment |
|---|---|---|---|---|---|---|
| `USER_READ` | `USER` | `READ` | Search, list, and view user directory, profile metadata, assigned roles, and desks | `GLOBAL` | No | `SYSTEM_ADMIN`, `AUDITOR` |
| `USER_CREATE` | `USER` | `CREATE` | Create a new user account and generate one-time temporary password | `GLOBAL` | **Yes** | `SYSTEM_ADMIN` |
| `USER_UPDATE` | `USER` | `UPDATE` | Update user profile fields (`fullName`, `email`) and desk scope assignments | `GLOBAL` | **Yes** | `SYSTEM_ADMIN` |
| `USER_LOCK` | `USER` | `UPDATE` | Administratively lock or unlock user accounts (with mandatory reason) | `GLOBAL` | **Yes** | `SYSTEM_ADMIN` |
| `USER_PASSWORD_RESET` | `USER` | `UPDATE` | Issue one-time 24h temporary password and revoke user's active sessions | `GLOBAL` | **Yes** | `SYSTEM_ADMIN` |
| `USER_ROLE_ASSIGN` | `USER` | `UPDATE` | Assign or replace RBAC roles on a user account (subject to SoD & session revocation) | `GLOBAL` | **Yes (Critical)** | `SYSTEM_ADMIN` |
| `ROLE_READ` | `ROLE` | `READ` | View role definitions, system/custom flags, and assigned permission matrices | `GLOBAL` | No | `SYSTEM_ADMIN`, `AUDITOR` |
| `ROLE_CREATE` | `ROLE` | `CREATE` | Create a new custom role definition (starts with zero permissions) | `GLOBAL` | **Yes** | `SYSTEM_ADMIN` |
| `ROLE_UPDATE` | `ROLE` | `UPDATE` | Update custom role display name, description, or active/inactive status | `GLOBAL` | **Yes** | `SYSTEM_ADMIN` |
| `ROLE_DELETE` | `ROLE` | `DELETE` | Delete an unassigned custom role (`is_system = FALSE` and 0 assigned users) | `GLOBAL` | **Yes** | `SYSTEM_ADMIN` |
| `ROLE_PERMISSION_UPDATE` | `ROLE` | `UPDATE` | Grant or revoke permissions on a modifiable role (subject to SoD & bulk session revocation) | `GLOBAL` | **Yes (Critical)** | `SYSTEM_ADMIN` |
| `ROLE_CHANGE_APPROVE` | `ROLE` | `APPROVE` | *(Reserved — inactive under Model 1)* Approve/reject proposed role-permission changes under 4-eyes Maker-Checker | `GLOBAL` | **Yes (Critical)** | **None (Inactive under Model 1)** |
| `AUDIT_READ` | `AUDIT` | `READ` | Query immutable `audit_events` trail (with PII-masked diff payloads) | `GLOBAL` | **Yes** | `SYSTEM_ADMIN`, `AUDITOR` |
| `SESSION_GLOBAL_READ` | `SESSION` | `GLOBAL_READ` | Inspect active sessions belonging to other users | `GLOBAL` | No | `SYSTEM_ADMIN`, `AUDITOR` |
| `SESSION_REVOKE` | `SESSION` | `DELETE` | Administratively revoke any user's active session | `GLOBAL` | **Yes** | `SYSTEM_ADMIN` |
| `REF_DATA_READ` | `REF_DATA` | `READ` | Read currencies, currency pairs, counterparties, holidays, and accessible trading books | `GLOBAL` *(Books desk-filtered for FO)* | No | `FO_TRADER`, `FO_SUPERVISOR`, `MO_RISK`, `BO_OPERATOR`, `FINANCE_VIEWER`, `AUDITOR`, `SYSTEM_ADMIN` |
| `REF_DATA_CREATE` | `REF_DATA` | `CREATE` | Create new reference data records (currencies, pairs, counterparties, holidays) | `GLOBAL` | **Yes** | `SYSTEM_ADMIN`, `BO_OPERATOR` *(Approved `V7`; `SYSTEM_ADMIN` may grant/revoke on modifiable roles)* |
| `REF_DATA_UPDATE` | `REF_DATA` | `UPDATE` | Update or deactivate reference data records (excluding Book STP fields) | `GLOBAL` | **Yes** | `SYSTEM_ADMIN`, `BO_OPERATOR` *(Approved `V7`; `SYSTEM_ADMIN` may grant/revoke on modifiable roles)* |
| `BOOK_STP_UPDATE` | `BOOK_STP` | `UPDATE` | Configure Book-level `stp_enabled` flag and `stp_max_amount_vnd` threshold (`ADR-0003`) | `GLOBAL` | **Yes (Critical)** | `SYSTEM_ADMIN` *(replaces `BOOK_STP_ADMIN`; review in Phase 2 if dedicated Risk/Ops role preferred)* |
| `FX_DEAL_READ` | `FX_DEAL` | `READ` | Read FX Spot deals, legs, cashflows, and trade events strictly within caller's assigned `DESK` | `DESK` | No | `FO_TRADER`, `FO_SUPERVISOR` |
| `FX_DEAL_GLOBAL_READ` | `FX_DEAL` | `GLOBAL_READ` | Read FX Spot deals, legs, cashflows, and trade events across all desks (read-only oversight) | `GLOBAL` | **Yes** | `MO_RISK`, `BO_OPERATOR`, `FINANCE_VIEWER`, `AUDITOR` |
| `FX_DEAL_CREATE` | `FX_DEAL` | `CREATE` | Capture a new FX Spot deal in `DRAFT` state within caller's assigned `DESK` | `DESK` | **Yes** | `FO_TRADER` |
| `FX_DEAL_UPDATE` | `FX_DEAL` | `UPDATE` | Edit an FX Spot deal while in `DRAFT` state within caller's assigned `DESK` | `DESK` | **Yes** | `FO_TRADER` |
| `FX_DEAL_SUBMIT` | `FX_DEAL` | `UPDATE` | Submit a `DRAFT` deal for 4-eyes approval (or STP auto-booking if enabled on Book) | `DESK` | **Yes** | `FO_TRADER` |
| `FX_DEAL_APPROVE` | `FX_DEAL` | `APPROVE` | Approve or reject a `PENDING_APPROVAL` deal under 4-eyes Maker-Checker (`approved_by != created_by`, same `DESK`) | `DESK` | **Yes (Critical)** | `FO_SUPERVISOR` |
| `FX_DEAL_CANCEL` | `FX_DEAL` | `CANCEL` | Cancel a `DRAFT` or `PENDING_APPROVAL` deal within caller's assigned `DESK` (mandatory reason) | `DESK` | **Yes** | `FO_TRADER`, `FO_SUPERVISOR` |
| `FX_DEAL_CANCEL_BOOKED` | `FX_DEAL` | `CANCEL` | Cancel an already `BOOKED` FX Spot deal and void its contractual cashflows (same `DESK`, mandatory reason) | `DESK` | **Yes (Critical)** | `FO_SUPERVISOR` |

> **Total Catalog Size:** **27 canonical permissions** (26 active across Phases 1–3; 1 reserved inactive `ROLE_CHANGE_APPROVE` for Model 2). Self-service endpoints (`/api/v1/auth/me`, `/api/v1/auth/logout`, `/api/v1/auth/logout-all`, `/api/v1/auth/change-password`, `/api/v1/auth/sessions` for own sessions) require `isAuthenticated()` without an explicit RBAC permission code.

---

## 4. Permission-Level Separation of Duties (SoD) Rules

Every **role-permission save** (checking permissions of that single role) AND every **user-role assignment** (checking the **union** of effective permissions across all roles assigned to the user) MUST pass **all** rules below. Any violation rejects the operation with `422 PERMISSION_SOD_VIOLATION` and publishes a `DENIED` audit event via `REQUIRES_NEW`.

| SoD Rule ID | Mutually Exclusive Set A | Mutually Exclusive Set B | Banking Rationale |
|---|---|---|---|
| **SOD-01 (FX Maker vs Checker)** | `{FX_DEAL_CREATE, FX_DEAL_UPDATE, FX_DEAL_SUBMIT}` | `{FX_DEAL_APPROVE, FX_DEAL_CANCEL_BOOKED}` | Enforces 4-eyes trading control (`BR-SOD-01`, `ADR-0003`); prevents a Trader from approving or post-book cancelling trades. |
| **SOD-02 (IAM/RBAC Admin vs FX Business)** | `{USER_CREATE, USER_UPDATE, USER_LOCK, USER_PASSWORD_RESET, USER_ROLE_ASSIGN, ROLE_CREATE, ROLE_UPDATE, ROLE_DELETE, ROLE_PERMISSION_UPDATE, SESSION_REVOKE}` | `{FX_DEAL_READ, FX_DEAL_GLOBAL_READ, FX_DEAL_CREATE, FX_DEAL_UPDATE, FX_DEAL_SUBMIT, FX_DEAL_APPROVE, FX_DEAL_CANCEL, FX_DEAL_CANCEL_BOOKED}` | Prevents security administrators from creating, approving, cancelling, or front-running FX trades (`ISO/IEC 27001` privileged-access separation). |
| **SOD-03 (STP Control vs FX Execution)** | `{BOOK_STP_UPDATE}` | `{FX_DEAL_CREATE, FX_DEAL_UPDATE, FX_DEAL_SUBMIT, FX_DEAL_APPROVE, FX_DEAL_CANCEL, FX_DEAL_CANCEL_BOOKED}` | Prevents a Trader or Supervisor from enabling STP or raising `stp_max_amount_vnd` to bypass 4-eyes approval on their own Book (`ADR-0003`). |
| **SOD-04 (Audit Independence vs Write Privileges)** | `{AUDIT_READ}` combined with `FX_DEAL_GLOBAL_READ` *(Auditor Oversight Profile)* — AND any user holding `AUDITOR` role | Any write/mutate permission (`USER_CREATE`, `USER_UPDATE`, `USER_LOCK`, `USER_PASSWORD_RESET`, `USER_ROLE_ASSIGN`, `ROLE_CREATE`, `ROLE_UPDATE`, `ROLE_DELETE`, `ROLE_PERMISSION_UPDATE`, `SESSION_REVOKE`, `REF_DATA_CREATE`, `REF_DATA_UPDATE`, `BOOK_STP_UPDATE`, `FX_DEAL_CREATE`, `FX_DEAL_UPDATE`, `FX_DEAL_SUBMIT`, `FX_DEAL_APPROVE`, `FX_DEAL_CANCEL`, `FX_DEAL_CANCEL_BOOKED`) | Note: `SYSTEM_ADMIN` legitimately holds `AUDIT_READ` for operational troubleshooting **without** `FX_DEAL_GLOBAL_READ`; an `AUDITOR` (or any custom role holding `AUDIT_READ` + `FX_DEAL_GLOBAL_READ`) MUST remain strictly read-only. |
| **SOD-05 (Desk Scope vs Global FX Read on FO Writers)** | `{FX_DEAL_CREATE, FX_DEAL_UPDATE, FX_DEAL_SUBMIT, FX_DEAL_APPROVE, FX_DEAL_CANCEL_BOOKED}` | `{FX_DEAL_GLOBAL_READ}` | Prevents Front Office trading/supervision accounts from bypassing Desk Anti-IDOR (`BR-IDOR-01`) and viewing rival desks' blotters. |
| **SOD-06 (RefData Mutation vs FX Execution)** | `{REF_DATA_CREATE, REF_DATA_UPDATE}` | `{FX_DEAL_CREATE, FX_DEAL_UPDATE, FX_DEAL_SUBMIT, FX_DEAL_APPROVE}` | Prevents Traders/Supervisors from altering currency pair rate tolerances (`max_tolerance_bps`) or counterparties to bypass trade controls. |
| **SOD-07 (Desk Assignment Requirement)** | Any effective permission with `Scope = DESK` (`FX_DEAL_READ`, `FX_DEAL_CREATE`, `FX_DEAL_UPDATE`, `FX_DEAL_SUBMIT`, `FX_DEAL_APPROVE`, `FX_DEAL_CANCEL`, `FX_DEAL_CANCEL_BOOKED`) | User having zero `ACTIVE` desks assigned | Generalizes `RoleSodPolicy.requiresDeskAssignment` so custom Front Office roles also enforce active Desk assignment. |

---

## 5. Default Role-to-Permission Matrix (Verified Against All SoD Rules)

| System Role Code | `is_system` | `permission_policy` | Assigned Standardized Permissions | SoD Verification |
|---|---|---|---|---|
| **`FO_TRADER`** | `TRUE` | `MODIFIABLE_WITH_SOD` *(subject to `DEC-RBAC-04`)* | `REF_DATA_READ`, `FX_DEAL_READ`, `FX_DEAL_CREATE`, `FX_DEAL_UPDATE`, `FX_DEAL_SUBMIT`, `FX_DEAL_CANCEL` | PASS (`SOD-01..07` satisfied; requires ≥1 active Desk) |
| **`FO_SUPERVISOR`** | `TRUE` | `MODIFIABLE_WITH_SOD` *(subject to `DEC-RBAC-04`)* | `REF_DATA_READ`, `FX_DEAL_READ`, `FX_DEAL_APPROVE`, `FX_DEAL_CANCEL`, `FX_DEAL_CANCEL_BOOKED` | PASS (`SOD-01..07` satisfied; requires ≥1 active Desk) |
| **`MO_RISK`** | `TRUE` | `MODIFIABLE_WITH_SOD` *(subject to `DEC-RBAC-04`)* | `REF_DATA_READ`, `FX_DEAL_GLOBAL_READ` | PASS (Read-only cross-desk oversight; zero FX writes) |
| **`BO_OPERATOR`** | `TRUE` | `MODIFIABLE_WITH_SOD` *(subject to `DEC-RBAC-04`)* | `REF_DATA_READ`, `REF_DATA_CREATE`, `REF_DATA_UPDATE`, `FX_DEAL_GLOBAL_READ` | PASS (`SOD-01..07` satisfied; Reference Data Admin + BO visibility) |
| **`FINANCE_VIEWER`** | `TRUE` | `MODIFIABLE_WITH_SOD` *(subject to `DEC-RBAC-04`)* | `REF_DATA_READ`, `FX_DEAL_GLOBAL_READ` | PASS (Read-only finance reporting) |
| **`AUDITOR`** | `TRUE` | **`LOCKED_READ_ONLY`** | `REF_DATA_READ`, `FX_DEAL_GLOBAL_READ`, `AUDIT_READ`, `USER_READ`, `ROLE_READ`, `SESSION_GLOBAL_READ` | PASS (Strict read-only; zero write permissions permitted) |
| **`SYSTEM_ADMIN`** | `TRUE` | **`LOCKED_CORE_ADMIN`** | `USER_READ`, `USER_CREATE`, `USER_UPDATE`, `USER_LOCK`, `USER_PASSWORD_RESET`, `USER_ROLE_ASSIGN`, `ROLE_READ`, `ROLE_CREATE`, `ROLE_UPDATE`, `ROLE_DELETE`, `ROLE_PERMISSION_UPDATE`, `AUDIT_READ`, `SESSION_GLOBAL_READ`, `SESSION_REVOKE`, `REF_DATA_READ`, `REF_DATA_CREATE`, `REF_DATA_UPDATE`, `BOOK_STP_UPDATE` | PASS (Zero `FX_DEAL_*` permissions; satisfies `SOD-02`, `SOD-03`, `SOD-04`; core admin permissions cannot be removed) |

### Explicit `SYSTEM_ADMIN` Safeguards
`SYSTEM_ADMIN` is **NOT** granted "all permissions":
1. **Zero Trading/FX Visibility or Execution:** `SYSTEM_ADMIN` holds **none** of the 8 `FX_DEAL_*` permissions (cannot view, capture, submit, approve, or cancel FX deals).
2. **Non-Removable Bootstrap Floor:** Core governance permissions (`USER_READ`, `USER_ROLE_ASSIGN`, `ROLE_READ`, `ROLE_PERMISSION_UPDATE`, `AUDIT_READ`) cannot be revoked from `SYSTEM_ADMIN` to prevent irreversible administrative lockout.
3. **Role Exclusivity Preserved:** A user assigned `SYSTEM_ADMIN` still cannot be combined with any business or `AUDITOR` role (`SOD-02` + `RoleSodPolicy` exclusivity).
4. **Last-Active-Admin & Self-Protection Preserved:** Existing `FOR UPDATE` row-level serialization on `roles(SYSTEM_ADMIN)` and self-demotion/self-lock guards remain mandatory.

---

## 6. Relational Model Summary (`[PROPOSED]` — Design Reference Only)

```text
users (V1/V2) ──< user_roles (V1) >── roles (V1 + ADR-0007 metadata columns)
                                         │
                                         └──< role_permissions (NEW) >── permissions (NEW, code-anchored)
```

- **Zero cross-module SQL Foreign Keys:** All 4 tables (`users`, `roles`, `permissions`, `role_permissions`, `user_roles`) reside inside the `auth` module's logical database ownership.
- **Runtime Projection:** On login and token refresh, `AuthService` loads the user's active roles and their bound `permissions` (`WHERE p.is_active = TRUE`) in one fetch-joined query, embeds sorted permission codes in the RS256 Access JWT `authorities` claim, and exposes them to downstream modules strictly through `CurrentUserProvider` (`AuthenticatedUser.authorities()`).
