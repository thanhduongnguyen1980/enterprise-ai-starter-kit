# ADR-0007: Dynamic DB-Backed RBAC, Role Lifecycle & Standardized Permission Catalog

- **Status:** `Approved` *(Decisions 1–3 & `DEC-RBAC-01..05` Approved by Human Gate on `2026-12-16`)*
- **Date:** `2026-12-16`
- **Owner:** `Principal Software Architect / Banking Security Architect`
- **State Label:** `[CURRENT — Model 1 MVP Implemented (V3 + V13); Model 2 Maker-Checker TARGET before Staging/Prod]`

> **Implementation status:** Model 1 Dynamic DB-backed RBAC (single-admin with Permission-Level SoD, bulk session revocation, and immutable audit trail) is implemented and reflected in [rbac-permission-catalog.md](../../security/rbac-permission-catalog.md) and [rbac-security-governance.md](../../security/rbac-security-governance.md). Model 2 (`role_change_proposals`, `ROLE_CHANGE_APPROVE` 4-eyes approval) remains `[TARGET]` before Staging/Production go-live. Sections §1.1, §4, and items marked `[PROPOSED]` below capture the pre-implementation Phase 1 baseline as historical decision context; verify live behavior against source, Flyway migrations (`V3`, `V7`, `V13`), and `tfx-v1.yaml`.
- **Companion Documents:**
  - Permission Catalog: [../../security/rbac-permission-catalog.md](../../security/rbac-permission-catalog.md)
  - Security Governance & Change Workflow: [../../security/rbac-security-governance.md](../../security/rbac-security-governance.md)
- **Related ADRs & Trackers:** `ADR-0001` (Modular Monolith Boundaries), `ADR-0002` (Built-in Auth / OIDC-Ready), `ADR-0003` (FX Maker-Checker & STP), `ADR-0005` (Idempotency & Outbox), `ADR-0006` (Contract-First OpenAPI 3.1), `docs/architecture/open-decisions.md` (`OD-12`, `OD-13`).
- **ADR Numbering Alignment Note:** The retired Phase 1 refactoring risk register (`DEC-01`, superseded by `docs/architecture/open-decisions.md` `OD-13`) previously earmarked `ADR-0007` for `desks` & `RoleAuthorityRegistry` ownership. This ADR resolves the `RoleAuthorityRegistry` / Dynamic RBAC decision under `ADR-0007`; `desks` table ownership between `auth` and `referencedata` is deferred to future `ADR-0008`.

---

## 1. Context & Problem Statement

### 1.1 Current State (`[CURRENT]`)
In Phase 1 of Treasury FX Engine (`TFX`), authorization is implemented as a **static code-bound RBAC model**:
- PostgreSQL (`V1__init_auth_and_audit.sql`) stores only `roles (role_id, code, name)` and `user_roles (user_id, role_id)` for 7 seeded canonical roles (`FO_TRADER`, `FO_SUPERVISOR`, `MO_RISK`, `BO_OPERATOR`, `FINANCE_VIEWER`, `AUDITOR`, `SYSTEM_ADMIN`). There are **no** `permissions` or `role_permissions` tables.
- All 13 fine-grained authorities (`AUDIT_READ`, `USER_READ`, `USER_ADMIN`, `SESSION_ADMIN`, `REF_DATA_READ`, `BOOK_STP_ADMIN`, `FX_DEAL_READ`, `FX_DEAL_GLOBAL_READ`, `FX_DEAL_CREATE`, `FX_DEAL_UPDATE`, `FX_DEAL_SUBMIT`, `FX_DEAL_APPROVE`, `FX_DEAL_CANCEL`) are hardcoded in Java inside `com.enterprise.tfx.auth.domain.RoleAuthorityRegistry`.
- Segregation of Duties (`RoleSodPolicy`) enforces exclusivity strictly by **hardcoded role code pairs** (e.g., `FO_TRADER` vs `FO_SUPERVISOR`, `SYSTEM_ADMIN` exclusivity, `AUDITOR` read-only exclusivity) rather than by effective permissions.
- Access JWTs (`JwtTokenService`) embed the resolved `roles` and `authorities` claims at login/refresh time (15-minute TTL). `JwtAuthenticationFilter` validates the RS256 signature and calls `SessionStatusChecker.isSessionActive(sessionId)` (checking `user_sessions.status = ACTIVE` and `users.status = ACTIVE`), then populates Spring Security `GrantedAuthority` directly from the JWT claims without querying DB permissions per request.
- Frontend `UserRolesTab.tsx` displays `Derived Effective Authorities (Read-Only)`; administrators cannot create custom roles or configure read/write/approve permissions per role.

### 1.2 Problem Statement
As TFX expands from Phase 1 (Auth + User Management + Audit) into Phase 2–3 (Reference Data, Book STP Config, FX Spot Deals) and enterprise banking operations, the static `RoleAuthorityRegistry` creates five structural gaps:
1. **Zero Runtime Configurability:** Adding a specialized operational role (e.g., Helpdesk password resetter without role-assignment rights, or Desk-scoped FX Viewer) requires a code change, build, and deployment.
2. **Coarse-Grained Administrative Privileges:** Existing coarse authorities (`USER_ADMIN`, `SESSION_ADMIN`, `BOOK_STP_ADMIN`) bundle unrelated operations (e.g., profile editing, password resets, locking, and role assignment) under one flag, violating strict Least Privilege.
3. **Role-Code-Coupled SoD:** Checking SoD only by hardcoded role codes cannot safely validate custom roles or modified role-permission sets.
4. **Cross-Module Evolution Friction:** Adding Phase 2–3 authorities forces edits to `auth/domain/RoleAuthorityRegistry.java` even when new capabilities belong to `referencedata/` or `fxdeal/`.
5. **Missing Formal Governance:** Without explicit lifecycle rules, change-audit snapshots, and stale-token invalidation rules, moving permissions into the database would introduce severe privilege-escalation risks.

### 1.3 Verified Document & Code Conflicts (Authoritative Resolution)
During discovery, four conflicts between existing docs and source code were identified and reconciled:
1. **`project-profile.yaml` (`maker_checker_required: true`) vs `OD-12` / `UserManagementService.java` (Single-Admin IAM):**
   - `project-profile.yaml` L15 specifies `maker_checker_required: true` with comment `4-eyes default; configurable STP per Book with audit trail` (governed by `ADR-0003` for FX Deals).
   - `open-decisions.md` (`OD-12`) and `UserManagementService.java` explicitly approved **Single-`SYSTEM_ADMIN` with mandatory `reason`, self/last-admin protection, and immutable audit** for MVP IAM administration.
   - **Authoritative Resolution:** `ADR-0003` remains authoritative for FX trading 4-eyes controls; `OD-12` remains authoritative for MVP IAM administration (Model 1 Single Administrator), while Production Compliance upgrade to Model 2 (Maker-Checker for RBAC mutations) is formally specified as a `PENDING HUMAN APPROVAL` gate before Production go-live.
2. **`fx-spot-brd.md` (`FO_SUPERVISOR` cancel) vs `RoleAuthorityRegistry.java` (`FX_DEAL_CANCEL` on both `FO_TRADER` and `FO_SUPERVISOR`) & `tfx-v1.yaml` (`/reject` endpoint):**
   - `fx-spot-brd.md` L32 & `OD-07` require `FO_SUPERVISOR` for `BOOKED -> CANCELLED`, while `RoleAuthorityRegistry.java` L34 also grants `FX_DEAL_CANCEL` to `FO_TRADER` (for `DRAFT`/`PENDING_APPROVAL` cancellation). Meanwhile `tfx-v1.yaml` L849 defines `/reject` without a dedicated `FX_DEAL_REJECT` permission.
   - **Authoritative Resolution:** `fx-spot-brd.md` and `ADR-0003` are authoritative for business rules. The Permission Catalog explicitly defines `FX_DEAL_CANCEL` (draft/pending cancellation) vs `FX_DEAL_CANCEL_BOOKED` (post-booking cancellation, sensitive) and `FX_DEAL_APPROVE` (approve/reject checker decision) — subject to Phase 3 contract sync.
3. **Coarse Phase 1 Authorities (`USER_ADMIN`, `SESSION_ADMIN`, `BOOK_STP_ADMIN`) vs Granular Action Permissions:**
   - Current controllers (`UserManagementController`, `UserSessionService`) and `tfx-v1.yaml` enforce `USER_ADMIN`, `SESSION_ADMIN`, `BOOK_STP_ADMIN`.
   - **Authoritative Resolution:** Existing `tfx-v1.yaml` and deployed controllers remain authoritative until the approved Dynamic RBAC implementation PR updates both contract and backend via expand-and-contract.
4. **Flyway Migration Numbering (`V3`..`V6`) in `ADR-0005` / `OD-12`:**
   - `ADR-0005` L26 reserves `V3__init_idempotency_and_outbox.sql` (`V4` RefData, `V5` FX Deals, `V6` Limits).
   - **Authoritative Resolution:** Applied `V1`/`V2` are immutable. Selecting the exact Flyway version slot for Dynamic RBAC (`V3` with an `ADR-0005` numbering addendum vs `V4`/`V7` sequenced after Phase 2) is marked **`PENDING HUMAN APPROVAL`**.

---

## 2. Decision Drivers (NFRs & Constraints)

- **Security & Compliance (`ISO/IEC 27001`, `NHNN Information Security & FX Controls`):**
  - Strict Least Privilege and Deny-by-Default at both Spring Security filter chain and `@PreAuthorize` / service layers.
  - Unbreakable Segregation of Duties (SoD) enforced at **permission-conflict level** so custom or edited roles can never combine mutually exclusive capabilities (e.g., Maker + Checker, System Admin + FX Trading, Auditor + Write).
  - Immutable, masked, transactionally consistent `audit_events` for every privileged read-denied or mutation action, with mandatory audit `reason` and before/after permission snapshots.
  - Zero stale-privilege window after a role's permissions change.
- **Architectural Integrity (`ADR-0001`, `ADR-0002`, `ADR-0006`):**
  - Preserve Modular Monolith boundaries (`auth/` owns `roles`, `permissions`, `role_permissions`, `user_roles`; zero cross-module SQL FKs; downstream modules consume `CurrentUserProvider` / `AuthenticatedUser.authorities()` only).
  - Preserve Contract-First OpenAPI 3.1 (`tfx-v1.yaml`) and zero new third-party dependencies without separate approval.
  - Preserve OIDC evolution path (`ADR-0002` Wave 7): external IdP supplies identity/groups while TFX maps or enforces standardized permission codes.
- **Data Integrity & Operability:**
  - Single local ACID PostgreSQL 16 transaction covering role/permission mutation, optimistic version check (`@Version`), bulk session revocation for affected users, and `audit_events` insertion.
  - Fast request-path latency (avoid unbounded N+1 joins on every HTTP request; leverage existing `SessionStatusChecker` + short-lived JWT with deterministic session revocation).

---

## 3. Considered Options & Comparative Evaluation

### 3.1 Decision 1 — RBAC Architecture Approach

| Evaluation Criterion | Option A: DB-Backed Role–Permission Matrix + Permission-Level SoD *(Selected)* | Option B: Retain Static Code Registry + Limited Configurability *(Rejected)* | Option C: Dynamic RBAC + Per-User Permission Overrides / ABAC Engine *(Rejected)* |
|---|---|---|---|
| **Architectural Consistency** | High — cleanly extends `auth/` domain & PostgreSQL schema; downstream modules stay unchanged (`CurrentUserProvider`). | High — minimal delta, but leaves `auth/domain/RoleAuthorityRegistry` coupled to every future module. | Low — introduces policy engine / user-override complexity contradicting Modular Monolith simplicity (`ponytail-enterprise`). |
| **Security & Access Control** | High — code-validated permission catalog + DB role mapping + server-side `@PreAuthorize`. | Medium — safe from UI misconfiguration, but forces coarse roles (`USER_ADMIN`), violating Least Privilege. | Low–Medium — per-user overrides cause *permission sprawl* and shadow privilege paths. |
| **SoD Enforcement** | Strong — domain engine evaluates **Permission-level conflict rules** across both single roles and multi-role user unions. | Rigid — hardcoded role-code pairs only; breaks immediately if new roles are introduced. | Complex — evaluating SoD across role inheritance + per-user allow/deny overrides is error-prone. |
| **Auditability** | Strong — DB rows with `@Version` + before/after permission snapshots in `audit_events` + SQL queryable effective entitlements. | Weak for operational reporting — auditors must inspect Java source code to verify role entitlements. | Weak — hard for ISO 27001 / NHNN auditors to certify who holds which effective right. |
| **Runtime Permission Evaluation** | Fast — loaded at login/refresh via indexed `user_roles -> role_permissions -> permissions` join; embedded in 15m RS256 JWT; invalidated immediately via bulk session revocation on mutation. | Fast — static in-memory `Map`. | Slower — requires per-request policy evaluation or distributed cache invalidation. |
| **Database Maintainability** | Clean — 2 normalized tables (`permissions`, `role_permissions`) + metadata columns on `roles`, zero cross-module FKs. | None — no DB changes, but code/DB drift risk grows as `roles` rows exist in DB without DB permissions. | High maintenance — override tables, expiry rules, conflict resolution precedence. |
| **Extensibility** | High — Phase 2–3 modules add canonical permissions via Flyway seed migrations without modifying `auth` business logic. | Low — every new module requires editing `auth/domain/RoleAuthorityRegistry.java`. | High, but over-engineered for MVP/Phase 2–3 needs. |
| **Backward Compatibility** | Preserved — all 7 canonical roles seeded with exact baseline entitlements; `AuthenticatedUser.authorities()` contract unchanged. | 100% preserved. | Breaking — changes user profile and authorization semantics substantially. |
| **Operational Complexity** | Controlled — adds role/permission admin UI + session-revocation blast radius control. | Lowest, but pushes every minor role adjustment into a software release cycle. | High — requires policy debugging tools and entitlement reconciliation jobs. |

**Decision 1 Result (`DECIDED`):** **Adopt Option A — Hybrid DB-Backed Role–Permission Matrix with Code-Defined Permission Catalog and Permission-Level SoD.**
- **Why Option A:** Delivers enterprise operational configurability, granular Least Privilege, DB-backed auditability for ISO 27001 / NHNN reviews, and modular extensibility for Phase 2–3 without violating Modular Monolith simplicity or introducing an external policy engine.
- **Key Guardrail (Hybrid Principle):** The **Permission Catalog** (`permissions` table rows) is **system-seeded and code-anchored** (because backend `@PreAuthorize` checks depend on stable permission codes); administrators configure **Custom Roles** and **Role-to-Permission assignments**, never arbitrary free-text permission strings.
- **Why Options B & C are Rejected:** Option B fails the core enterprise requirement for granular read/write/approve role configuration and keeps `auth/` coupled to every module's static code map. Option C (user-level overrides / ABAC engine) creates unacceptable audit sprawl, SoD bypass risk, and premature complexity.

---

### 3.2 Decision 2 — Role Lifecycle & Change Governance

#### 3.2.1 Role Lifecycle Separation (`DECIDED`)
The architecture enforces strict separation across three independent administrative concerns:
1. **Role Definition Management:** Creating, renaming/describing, activating/deactivating, or deleting **custom** role shells (`roles` metadata).
2. **Role Permission Management:** Modifying the set of permissions bound to a role (`role_permissions`), subject to Permission-Level SoD, protected-role invariants, and bulk session revocation.
3. **User-to-Role Assignment:** Binding roles (and desks) to individual users (`user_roles`, `user_desks`), subject to multi-role union Permission-Level SoD, self-demotion protection, and last-active-admin protection.

**Lifecycle Rules (`DECIDED`, detailed in `rbac-security-governance.md`):**
- **System-Defined Roles (`is_system = TRUE`):** The 7 canonical MVP roles (`FO_TRADER`, `FO_SUPERVISOR`, `MO_RISK`, `BO_OPERATOR`, `FINANCE_VIEWER`, `AUDITOR`, `SYSTEM_ADMIN`) are **immutable in existence** (cannot be deleted, code cannot be renamed, cannot be deactivated).
- **Modifying Permissions of Existing System Roles:**
  - `SYSTEM_ADMIN` and `AUDITOR` have **hard permission lock boundaries (`permission_policy = LOCKED_CORE`)**:
    - `SYSTEM_ADMIN` core governance rights cannot be stripped (preventing system lockout), and **business trading/approval permissions (`FX_DEAL_*`) can NEVER be added** to `SYSTEM_ADMIN`.
    - `AUDITOR` is strictly read-only (`is_read_only = TRUE` invariant): **zero write/mutate/admin permissions can ever be added** to `AUDITOR`.
  - Operational business system roles (`FO_TRADER`, `FO_SUPERVISOR`, `MO_RISK`, `BO_OPERATOR`, `FINANCE_VIEWER`) **MAY** have their non-restricted permissions adjusted within strict Permission-Level SoD constraints, OR locked completely if Compliance prefers custom-role-only customization (flagged in Section 7 as a business confirmation item).
- **Custom Roles (`is_system = FALSE`):**
  - **Creation:** Permitted by authorized administrators (`ROLE_CREATE`) with unique uppercase code (`^[A-Z][A-Z0-9_]{2,31}$`), description, optional initial permission set (defaulting to **empty / zero permissions** — Deny-by-Default), and mandatory audit `reason`.
  - **Deletion:** Permitted (`ROLE_DELETE`) **ONLY** for `is_system = FALSE` roles that have **zero assigned users** (active, locked, or disabled — or zero active/locked users if soft-deactivation `INACTIVE` is used; hard delete blocked whenever any `user_roles` reference exists, returning `409 ROLE_IN_USE`).
- **Default Role Behavior:** New users receive **no implicit default role** (`CreateUserRequest.roleCodes` requires explicit assignment); new custom roles start with **zero permissions** until explicitly granted.

#### 3.2.2 Role Permission Change Governance: Model 1 vs Model 2

| Evaluation Criterion | Model 1: Single Administrator (`SYSTEM_ADMIN` + Mandatory Reason) *(Selected for MVP / Active-Dev)* | Model 2: 4-Eyes Maker-Checker Proposal Workflow *(Evaluated; Deferred / Production Compliance Gate)* |
|---|---|---|
| **Security Posture** | Medium-High — mitigates accidental misconfiguration via Permission-Level SoD, protected-role invariants, optimistic lock, immutable before/after audit, and immediate session revocation; **residual risk:** a single compromised `SYSTEM_ADMIN` can modify non-locked roles unilaterally. | Very High — eliminates unilateral insider privilege manipulation by enforcing `checker_id != maker_id` at both service and DB `CHECK` constraint levels. |
| **Operational Complexity** | Low — works smoothly with a single seeded `SYSTEM_ADMIN` in local dev, UAT, and small-team deployments (consistent with `OD-12`). | High — requires at least **two independent active `SYSTEM_ADMIN` accounts** at all times, plus proposal queue tables, expiry jobs, concurrent-edit locking, and approval UI. |
| **Consistency with Current System** | 100% consistent with `OD-12` (`UserManagementService`: single `SYSTEM_ADMIN` + mandatory `reason` + immutable audit). | Consistent with `ADR-0003` (FX Deals 4-eyes) and `project-profile.yaml` (`maker_checker_required: true`), but differs from current `UserManagementService`. |
| **Auditability** | Strong — atomic mutation + `ROLE_PERMISSIONS_UPDATED` with `before`, `after`, `added`, `removed`, `reason`, `revokedSessionsCount`. | Strongest — separate `ROLE_CHANGE_PROPOSED`, `ROLE_CHANGE_APPROVED`/`REJECTED`/`CANCELLED`/`EXPIRED` audit chain. |

**Decision 2.2 Result (`DECIDED` for MVP/Phase 1–2; `PENDING HUMAN APPROVAL` for Production Upgrade Gate):**
- **Adopt Model 1 (Single Administrator with Hard Guardrails)** for the initial Dynamic RBAC implementation, maintaining operational parity with `OD-12` and avoiding bootstrap deadlock in single-admin dev/UAT environments.
- **Compensating Controls Required Under Model 1:**
  1. Mandatory non-blank audit `reason` (min 3–500 chars) on every role definition or permission mutation.
  2. Server-side **Permission-Level SoD** + **`SYSTEM_ADMIN` / `AUDITOR` hard boundary locks** (cannot be bypassed even by `SYSTEM_ADMIN`).
  3. Optimistic locking (`roles.version` / `expectedVersion`) preventing lost updates.
  4. Atomic **bulk session revocation** for all users assigned to a mutated role within the same transaction.
  5. Immutable `audit_events` capturing exact before/after permission snapshots, actor, trace ID, and affected user/session count.
- **Forward Compatibility for Model 2 (Maker-Checker):** Because `project-profile.yaml` targets ISO/IEC 27001 and NHNN banking controls, [../../security/rbac-security-governance.md](../../security/rbac-security-governance.md) fully specifies the **Model 2 Maker-Checker workflow** (proposal lifecycle, anti-self-approval DB constraint, concurrency rules, disabled-admin handling) so Compliance can mandate activating Model 2 before Production go-live (`PENDING HUMAN APPROVAL`).

---

### 3.3 Decision 3 — Standardized Permission Catalog (`DECIDED`)

**Decision 3 Result (`DECIDED`):** **Standardize the Permission Catalog in this phase** across all 7 resource groups (`USER`, `ROLE`, `AUDIT`, `SESSION`, `REF_DATA`, `FX_DEAL`, `BOOK_STP`) with explicit `<RESOURCE>_<ACTION>` naming, scope semantics (`SELF`, `DESK`, `GLOBAL`), sensitivity classification, and Permission-Level SoD rules — documented in full in [../../security/rbac-permission-catalog.md](../../security/rbac-permission-catalog.md).

**Key Standardization Decisions:**
1. **No Universal `ADMIN` Catch-All:** Decompose administrative powers into explicit least-privilege permissions (`ROLE_READ`, `ROLE_CREATE`, `ROLE_UPDATE`, `ROLE_DELETE`, `ROLE_PERMISSION_UPDATE`; granular `USER_*` actions; `SESSION_GLOBAL_READ`/`SESSION_REVOKE`; `BOOK_STP_UPDATE`). Legacy Phase 1 codes (`USER_ADMIN`, `SESSION_ADMIN`, `BOOK_STP_ADMIN`) are mapped explicitly through an **expand-and-contract transition plan** (`PENDING HUMAN APPROVAL` on immediate cutover vs dual-check deprecation window).
2. **`READ` vs `GLOBAL_READ` Strictly Separated:** `FX_DEAL_READ` is strictly **Desk-scoped** (`desk_id IN user.deskIds`, Anti-IDOR); `FX_DEAL_GLOBAL_READ` grants cross-desk read visibility (for `MO_RISK`, `BO_OPERATOR`, `FINANCE_VIEWER`, `AUDITOR` — **never** granted by default to Front Office traders/supervisors).
3. **`DELETE` vs `CANCEL` Strictly Separated:** `DELETE` applies exclusively to non-financial unused configuration entities (`ROLE_DELETE` for unused custom roles); financial/audit entities are **never hard-deleted** (`FX_DEAL_CANCEL` / `FX_DEAL_CANCEL_BOOKED` for deal lifecycle; `USER_LOCK` for administrative account lock/unlock; `AUDIT` has strictly `AUDIT_READ` only — zero write/delete permissions exist in the catalog).
4. **Least-Privilege `SYSTEM_ADMIN`:** `SYSTEM_ADMIN` receives IAM, Role, Session, Audit, Reference Data Read, and Book STP Config permissions — and is **explicitly denied all `FX_DEAL_*` trading/approval permissions** by hard SoD rule.

---

## 4. Security Implications & Cross-Cutting Verification

Cross-checking all 12 mandatory security requirements against **Current Architecture (`[CURRENT]`)** vs **Target ADR-0007 (`[TARGET]`)**:

| # | Security Requirement | Current Architecture (`[CURRENT]`) | Target ADR-0007 (`[TARGET]`) | Gap / Architectural Limitation |
|---|---|---|---|---|
| 1 | **Least Privilege** | Partial — coarse `USER_ADMIN`, `SESSION_ADMIN`, `BOOK_STP_ADMIN` bundle unrelated privileges. | Guaranteed via standardized granular Permission Catalog & empty-by-default custom roles. | Requires expand-and-contract cutover from legacy `*_ADMIN` authorities. |
| 2 | **Deny by Default** | Guaranteed (`SecurityConfig` `anyRequest().authenticated()` + explicit `@PreAuthorize`). | Preserved & strengthened (new custom roles start with 0 permissions). | None. |
| 3 | **Separation of Duties (SoD)** | Partial — enforced only on hardcoded 7 role codes (`RoleSodPolicy`). | Guaranteed at **Permission-Conflict Level** across single roles AND multi-role user unions. | Current `RoleSodPolicy` cannot protect custom roles until replaced/extended. |
| 4 | **No Self-Approval (Maker-Checker)** | Guaranteed for FX Deals (`ADR-0003` design); **NOT present for IAM/RBAC** (Model 1). | Under Model 1: N/A (compensated by self-demotion block + hard SoD). Under Model 2: DB `CHECK (reviewed_by <> proposed_by)` + service guard. | **Cannot be guaranteed for RBAC under Model 1** (single-admin trust ceiling). |
| 5 | **Immutable Audit History** | Guaranteed at DB layer (`trg_audit_events_immutable` trigger in `V1`). | Preserved for all Role/Permission events; `AUDIT` has zero write/delete permissions. | **Local DB gap (`DEC-03`):** `application.yml` defaults to `neondb_owner` (table owner can drop trigger); Staging/Prod MUST use least-privilege `tfx_app` role. |
| 6 | **Mandatory Reason for Privileged Changes** | Guaranteed for `updateUserRoles`, `lock`, `unlock`, `resetPassword`; not yet applicable to roles. | Mandatory non-blank `reason` (`3..500` chars) enforced by `@Valid` and service guard on all role/permission mutations. | None once implemented. |
| 7 | **Protection Against Privilege Escalation** | Partial — `SYSTEM_ADMIN` cannot demote self or assign conflicting static roles, but `RoleAuthorityRegistry` is static. | Guaranteed via locked `SYSTEM_ADMIN`/`AUDITOR` boundaries, Permission-Level SoD, and prohibiting granting permissions the catalog marks restricted/incompatible. | Under Model 1, a compromised `SYSTEM_ADMIN` can still modify non-locked business roles within SoD bounds (mitigated only by Model 2 + MFA in Wave 7). |
| 8 | **Server-Side Authorization Enforcement** | Guaranteed (`@EnableMethodSecurity`, `@PreAuthorize`, `UserAccessGuard`). | Guaranteed identically on all new `/api/v1/roles/**` endpoints and services. | None. |
| 9 | **No Reliance on Frontend-Only Checks** | Guaranteed — Frontend `hasAuthority(...)` is UX gating only. | Preserved — Backend enforces every permission check independently. | None. |
| 10 | **Consistent AuthZ Across REST & Services** | Guaranteed in `UserManagementController` + `UserAccessGuard`, `AuditQueryController`. | Guaranteed via dual enforcement: `@PreAuthorize` at Controller + `RoleAccessGuard` / `UserAccessGuard` in `application/` service. | Requires keeping `tfx-v1.yaml` and `@PreAuthorize` codes synchronized via contract tests. |
| 11 | **Protection Against Stale Permission Caches** | **Gap for Role Changes:** Access JWT caches `authorities` for 15 minutes; `SessionStatusChecker` only checks `user_sessions.status = ACTIVE` & `users.status = ACTIVE`. | **Guaranteed via Atomic Bulk Session Revocation:** Mutating a role's permissions revokes all active `user_sessions` of users holding that role in the same DB transaction; `JwtAuthenticationFilter` rejects revoked `sid` on the very next HTTP request (`401`). | **Cannot be guaranteed without session revocation or live DB authority lookup** (if `SessionStatusChecker` were bypassed or disabled in a distributed service, JWT could remain stale up to 15m TTL). |
| 12 | **Transactional Consistency (Changes + Audit)** | Guaranteed for `SUCCESS` mutations (`AuditEventPublisher` participates in caller `@Transactional`); `DENIED` uses `REQUIRES_NEW` so denials survive rollback. | Preserved identically: Role/Permission update + `roles.version` increment + bulk session revocation + `SUCCESS` audit event commit atomically in one PostgreSQL transaction. | **Known operational caveat:** `REQUIRES_NEW` `DENIED` audit log can fail independently if DB is unreachable (acceptable fail-closed behavior since the denied exception still aborts the request). |

---

## 5. Consequences & Trade-Offs

### Positive Consequences
- Operational teams can configure granular custom roles (e.g., read-only desk viewers, helpdesk password-reset operators) without backend deployments.
- Auditors (ISO/IEC 27001, NHNN) can query authoritative role-to-permission entitlements directly from PostgreSQL and inspect full before/after diffs in `audit_events`.
- Future modules (`referencedata/`, `fxdeal/`, Wave 2B `limit/`) onboard new permissions cleanly via Flyway seed rows without modifying `auth/` Java registries.
- Permission-Level SoD eliminates the brittleness of hardcoded role-code exclusivity checks.

### Negative Consequences & Mitigations
- **Bulk Session Revocation UX Impact:** Editing permissions of a widely assigned role (e.g., `FO_TRADER`) immediately logs out all active users holding that role so stale JWTs cannot execute revoked actions. *Mitigation:* Display an explicit confirmation banner in the UI showing the affected active user/session count before committing the change.
- **Single-Admin Trust Ceiling (Model 1):** Until Model 2 (Maker-Checker) is activated, a single compromised `SYSTEM_ADMIN` account can alter non-locked business role permissions within SoD rules. *Mitigation:* Enforce hard `SYSTEM_ADMIN`/`AUDITOR` boundaries, Permission-Level SoD, immutable audit alerts, and plan Model 2 + MFA activation before Production.
- **Migration Coordination:** Replacing coarse `USER_ADMIN`/`SESSION_ADMIN`/`BOOK_STP_ADMIN` touches existing controllers, OpenAPI `tfx-v1.yaml`, frontend `hasAuthority(...)` checks, and tests. *Mitigation:* Use a disciplined expand-and-contract sequence approved via Human Gate.

---

## 6. Impact Assessment Matrix (`[PROPOSED]` — No Files Modified in This Phase)

| Component | Required Change | Reason | Risk | Dependency |
|---|---|---|---|---|
| **Database** | Add tables `permissions` (`permission_id`, `code`, `resource`, `action`, `scope`, `description`, `is_sensitive`, `is_active`, `created_at_utc`) and `role_permissions` (`role_id`, `permission_id`, `granted_at_utc`, `granted_by`); extend `roles` with `description`, `is_system`, `permission_policy`, `status`, `version` (`@Version`), `created_by`, `updated_by`, `created_at_utc`, `updated_at_utc`. (If Model 2 enabled later: add `role_change_proposals`). | Persist standardized catalog and dynamic role-permission bindings with optimistic locking and system-role protection while preserving `V1` zero cross-module FK rule. | Medium — schema mistakes or missing constraints could allow orphan mappings or invalid role mutations. | Human approval of ADR-0007 + Flyway slot decision (`OD-13`). |
| **Flyway** | Create a new expand-only migration (`V3__init_dynamic_rbac.sql` OR `V4`/`V7` depending on Phase 2 sequencing — **NOT created in this phase**). Seed all canonical `permissions` rows, backfill `is_system=TRUE` & `permission_policy` on the 7 `V1` roles, and seed initial `role_permissions` matching current `RoleAuthorityRegistry` + granular equivalents. Never alter `V1` or `V2`. | Reproducible, auditable, backward-compatible schema & baseline entitlement seeding across all environments. | Medium — Flyway version numbering conflict with `ADR-0005` (`V3` reserved for Idempotency/Outbox). | Human approval of exact Flyway version number (`DEC-RBAC-03`). |
| **Backend Security** | Keep `common/security` (`SecurityConfig`, `JwtAuthenticationFilter`, `AuthenticatedUser`, `CurrentUserProvider`) structurally unchanged; verify `SessionStatusChecker` revokes access immediately when `user_sessions` are bulk-revoked; update `@PreAuthorize` annotations if coarse `*_ADMIN` codes are retired. | Maintain zero `common -> auth` coupling and enforce zero stale-JWT window after role edits. | High — mistyped `@PreAuthorize` permission code can lock out endpoints or open unintended access. | Standardized Permission Catalog approval + `@WebMvcTest` negative tests. |
| **RBAC Services** | Within `com.enterprise.tfx.auth`: add `PermissionEntity`, `PermissionRepository`, `PermissionSodPolicy` (replacing/wrapping `RoleSodPolicy`), `RoleQueryService`, `RoleManagementService`, `RoleManagementController` (`/api/v1/roles/**`), `PermissionCatalogIntegrityValidator` (startup check ensuring DB catalog covers required codes); refactor `UserEntity.resolveAuthorities()` to read from `RoleEntity.getPermissions()` (with proper fetch-join query to prevent N+1). | Implement dynamic DB-backed role lifecycle, Permission-Level SoD, optimistic locking, bulk session revocation, and transactional audit logging inside existing `auth/` 4-layer DAG (`ArchitectureBoundaryTest`). | High — lazy-loading N+1 queries on login/refresh, missed SoD pair, or broken `ArchitectureBoundaryTest` layer boundary. | Database + Flyway migration + `UserSessionService` bulk revocation method by `roleId`. |
| **User Management** | Update `UserAccessGuard` & `UserManagementService` to evaluate **Permission-Level SoD across the union of all roles assigned to a user** (instead of hardcoded 7 role codes), and verify Desk requirement dynamically whenever a user's resolved permissions include any `DESK`-scoped Front Office permission (`FX_DEAL_CREATE`, `FX_DEAL_APPROVE`, etc.); add `revokeAllActiveSessionsByRoleId(...)` in `UserSessionService`. | Ensure custom roles obey identical Maker-Checker, Limit, Auditor, Admin, and Desk Anti-IDOR invariants when assigned to users. | High — regression in self-demotion, last-active-admin (`FOR UPDATE`), or Front Office desk-assignment checks. | `PermissionSodPolicy` + `UserRepository` / `UserSessionRepository` bulk query (`@Param` enum bindings only). |
| **Audit** | Reuse existing `audit` module (`AuditEventPublisher`, `AuditQueryController`) with zero schema change; emit new standardized actions (`ROLE_CREATED`, `ROLE_UPDATED`, `ROLE_DELETED`, `ROLE_PERMISSIONS_UPDATED`, `ROLE_MUTATION_DENIED`) with `resourceType="ROLE"`, before/after sorted permission diffs, mandatory `reason`, and `revokedSessionsCount`. | Maintain immutable append-only compliance trail (`trg_audit_events_immutable`) and MaskingUtils PII safety. | Low — `audit_events.redacted_diff` (`JSONB`) already supports structured diffs; must verify no PII leaks. | Existing `audit` module (`AuditEventPublisher`). |
| **OpenAPI (`tfx-v1.yaml`)** | **Do NOT modify in this phase.** In implementation PR: add `RoleManagement` tag & endpoints (`GET /api/v1/permissions`, `GET /api/v1/roles`, `POST /api/v1/roles`, `GET /api/v1/roles/{roleId}`, `PUT /api/v1/roles/{roleId}`, `PUT /api/v1/roles/{roleId}/permissions`, `DELETE /api/v1/roles/{roleId}`); extend `RoleSummaryResponse` with `description`, `isSystem`, `permissionPolicy`, `status`, `version`, `assignedUserCount`; add RBAC error codes (`ROLE_ALREADY_EXISTS`, `ROLE_IN_USE`, `SYSTEM_ROLE_PROTECTED`, `PERMISSION_SOD_VIOLATION`, `UNKNOWN_PERMISSION_CODE`); regenerate `frontend/src/api/generated/tfx-v1.d.ts`. | Uphold Contract-First OpenAPI 3.1 (`ADR-0006`) and keep `/api/v1/users/roles` backward-compatible for User Management dropdowns. | Medium — breaking existing `RoleSummaryResponse` consumers if new fields are not additive or coordinated with frontend regeneration. | ADR-0007 approval + Human Gate for `tfx-v1.yaml` edit. |
| **Frontend** | Create standalone `frontend/src/features/roles/` feature (`api/rolesApi.ts`, `api/useRoles.ts`, `components/RoleManagementPanel.tsx`, `RolePermissionMatrix.tsx`, `CreateRoleModal.tsx`) grouped by Resource × Action matrix with SoD conflict hints, affected-session warning before save, and mandatory audit reason; update `AppRoutes.tsx` & `AppLayout.tsx` nav gated by `ROLE_READ`; update `UserRolesTab.tsx` to display dynamic role permissions. | Preserve strict Feature-Based Frontend architecture (`frontend/AGENTS.md`) without adding npm dependencies. | Medium — complex checkbox matrix state and permission-code alignment with Backend `@PreAuthorize`. | Regenerated `tfx-v1.d.ts` + Backend `/api/v1/roles/**` endpoints. |
| **Tests** | Add unit tests for `PermissionSodPolicy` (all conflict pairs + multi-role union + custom roles), `RoleManagementServiceTest` (lifecycle, `SYSTEM_ADMIN`/`AUDITOR` lock, `ROLE_IN_USE`, optimistic lock, bulk session revocation, audit diff), `RoleManagementControllerTest` (`@WebMvcTest` AuthZ/401/403/409/422), `RepositoryJpqlContractTest` & `ArchitectureBoundaryTest` verification, and Vitest UI tests for `RolePermissionMatrix` + `ProtectedRoute`. Recommend PostgreSQL `@DataJpaTest` via Testcontainers (`DEC-05`). | Guarantee zero security regressions, zero stale-session bypasses, and unbroken DAG boundaries. | Medium — without Testcontainers PostgreSQL, JPQL bulk session revocation and FK constraints rely on live DB verification (`RSK-01`). | Backend & Frontend implementation + optional Testcontainers approval (`DEC-05`). |

---

## 7. Migration Strategy & Backward Compatibility Plan (`[PROPOSED]` — No Migration Created)

1. **Expand-and-Contract Flyway Strategy:**
   - Never modify applied `V1__init_auth_and_audit.sql` or `V2__add_user_management_columns.sql`.
   - New migration adds `permissions`, `role_permissions`, and nullable/defaulted columns on `roles` (`is_system BOOLEAN NOT NULL DEFAULT FALSE`, `permission_policy VARCHAR(32) NOT NULL DEFAULT 'CUSTOM'`, `status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE'`, `version BIGINT NOT NULL DEFAULT 0`, `description VARCHAR(255)`).
   - Seed `permissions` catalog deterministically using fixed canonical UUIDs (matching `V1` deterministic UUID style) and map all 7 existing `V1` roles to their baseline permission sets inside the same migration transaction.
2. **Legacy Authority Transition Strategy (`PENDING HUMAN APPROVAL` — `DEC-RBAC-02`):**
   - **Option T1 (Recommended — Clean Cutover in Implementation PR):** Replace `USER_ADMIN`, `SESSION_ADMIN`, `BOOK_STP_ADMIN` with granular codes (`USER_CREATE`, `USER_UPDATE`, `USER_LOCK`, `USER_PASSWORD_RESET`, `USER_ROLE_ASSIGN`, `SESSION_GLOBAL_READ`, `SESSION_REVOKE`, `BOOK_STP_UPDATE`) across Backend `@PreAuthorize`, `tfx-v1.yaml`, and Frontend in one atomic PR (safe because TFX is currently `lifecycle_stage: active-dev` with zero external production API consumers).
   - **Option T2 (Transitional Dual-Check):** Retain legacy `USER_ADMIN` / `SESSION_ADMIN` / `BOOK_STP_ADMIN` codes temporarily alongside granular codes until Phase 3.
3. **Rollback Plan:**
   - Before any custom roles are created in Staging/Prod, application rollback is safe as long as `V1` tables (`roles`, `user_roles`) remain structurally intact and additive columns on `roles` have defaults.
   - If rolling back code to pre-ADR-0007 binaries, `RoleAuthorityRegistry` continues resolving the 7 canonical roles seamlessly while ignoring custom roles (though active sessions must be cleared).

---

## 8. Open Decisions Requiring Explicit Human Approval Before Implementation

| Decision ID | Question | Approved Decision | Status |
|---|---|---|---|
| **DEC-RBAC-01** | Approve `ADR-0007` (Option A: DB-backed Role–Permission Matrix + Permission-Level SoD, Model 1 Single Admin for MVP, Standardized Permission Catalog)? | **Approved** — unlocks Target LLD & Implementation Plan. | `Approved (2026-12-16)` |
| **DEC-RBAC-02** | Retire coarse `USER_ADMIN` / `SESSION_ADMIN` / `BOOK_STP_ADMIN` cleanly in the implementation PR (Option T1) vs retain them as dual-check aliases (Option T2)? | **Option T1 Approved** — clean cutover retiring legacy `*_ADMIN` codes in one atomic PR (`lifecycle_stage: active-dev`). | `Approved (2026-12-16)` |
| **DEC-RBAC-03** | Confirm Flyway migration version slot: `V3__init_dynamic_rbac.sql` (shifting `ADR-0005` Idempotency/Outbox to `V4`) OR sequence Dynamic RBAC after Phase 2 (`V5`/`V6`)? | **`V3__init_dynamic_rbac.sql` Approved** — `ADR-0005` updated with addendum shifting Idempotency/Outbox to `V4`. | `Approved (2026-12-16)` |
| **DEC-RBAC-04** | May `SYSTEM_ADMIN` modify permissions of the 5 operational system roles (`FO_TRADER`, `FO_SUPERVISOR`, `MO_RISK`, `BO_OPERATOR`, `FINANCE_VIEWER`) within SoD rules, OR should all 7 system roles be immutable templates (forcing customization via Custom Roles only)? | **`MODIFIABLE_WITH_SOD` Approved** — the 5 operational system roles may be tuned within hard Permission-Level SoD (`SOD-01..07`); `SYSTEM_ADMIN` (`LOCKED_CORE_ADMIN`) and `AUDITOR` (`LOCKED_READ_ONLY`) remain strictly locked. | `Approved (2026-12-16)` |
| **DEC-RBAC-05** | Confirm whether **Model 2 (4-Eyes Maker-Checker for RBAC mutations)** is mandatory before Staging/Production go-live (NHNN / ISO 27001 compliance sign-off). | **Approved** — keep **Model 1** for MVP/active-dev; mandate **Model 2** (`role_change_proposals`, `reviewed_by <> proposed_by`) as a Production Hardening gate before Staging/Production go-live. | `Approved (2026-12-16)` |
