# AI Agent Context Handoff — Dynamic RBAC Configuration (`ADR-0007`)

- **Document Path:** `docs/ai-context/HANDOFF_RBAC_DYNAMIC_CONFIGURATION.md`
- **Created:** `2026-12-16`
- **Repository:** `d:\enterprise-ai-starter-kit` — **Treasury FX Engine (`TFX`)** (`com.enterprise.tfx`)
- **Git Branch / HEAD:** `feat/new-feature` @ `02e7028` *(uncommitted documentation-only working tree changes listed in §C)*
- **Current Phase:** **Dynamic RBAC Decision Finalization Completed (`Proposed`)** — **Implementation NOT Started (Blocked at Human Approval Gate)**

> **Important for Next Agent:** This handoff is self-contained and verified directly against repository files as of `2026-12-16`. Do **NOT** assume any `PENDING HUMAN APPROVAL` decision is approved, and do **NOT** start writing code, SQL migrations, or OpenAPI edits until the human explicitly approves the open gates in §E.

---

## A. Project Context

### 1. Project Overview
- **Product:** Treasury FX Engine (`TFX`), a Financial Services / Banking FX Spot trading and operations platform governed by `ISO/IEC 27001` and `NHNN Information Security & FX Controls` (`PCI-DSS` explicitly excluded per `project-profile.yaml` & `OD-03`).
- **Lifecycle Stage:** `active-dev` (`project-profile.yaml`).
- **Architecture Style:** **Modular Monolith** inside a single Maven-orchestrated Monorepo (`pom.xml` -> `backend/` + `frontend/`).

### 2. Current Architectural Baseline (`[CURRENT]`)
- **Phase 1 + User Management (`V2`) + Modular Monolith Remediation** is completed, verified, and committed at `02e7028`:
  - **Backend:** Java 17, Spring Boot 3.4.5, PostgreSQL 16, Flyway (`V1`, `V2` applied), JDK 17 RS256 Access JWT (15m TTL, RAM) + Rotating `HttpOnly; Secure; SameSite=Strict` Refresh Cookie (8h TTL, `family_id` reuse detection). Strict acyclic module DAG (`auth -> audit -> common`; `limit -> ∅`) and 4-layer `auth` DAG (`api -> application -> infrastructure -> domain`) enforced automatically by `ArchitectureBoundaryTest` (64/64 backend tests passing at baseline `02e7028`).
  - **Frontend:** React 18, TypeScript 5, Tailwind CSS v4, Vite 6, Vitest + React Testing Library, Contract-First OpenAPI generated types (`frontend/src/api/generated/tfx-v1.d.ts`). Strict Feature-Based structure (`features/auth/`, `features/users/`, `features/audit/`, `routes/AppLayout.tsx`, `components/ui/`) (21/21 Vitest tests + `tsc` + `eslint` + `vite build` passing at baseline `02e7028`).
- **Static RBAC Limitation Being Addressed:**
  - PostgreSQL `V1__init_auth_and_audit.sql` stores `roles` (7 seeded roles) and `user_roles`, with **no** `permissions` or `role_permissions` tables.
  - All 13 authorities are hardcoded in `com.enterprise.tfx.auth.domain.RoleAuthorityRegistry`.
  - Segregation of Duties (`RoleSodPolicy`) validates hardcoded role-code combinations only.
  - `UserRolesTab.tsx` displays effective authorities as read-only; no UI or API exists to create custom roles or configure read/write/approve permissions per role.

### 3. Current Task Objectives
1. Finalize and document the three core Dynamic RBAC architectural & security decisions (`ADR-0007`, Permission Catalog, Security Governance, `AGENTS.md` guardrails, Impact Assessment) — **COMPLETED (`Proposed`)**.
2. Obtain explicit human sign-off on `DEC-RBAC-01..05` (`OD-13`).
3. Once approved, proceed to **Target LLD & Implementation Plan** (Flyway migration, `tfx-v1.yaml` contract updates, `com.enterprise.tfx.auth` implementation, `frontend/src/features/roles/`, and full test verification).

---

## B. Decisions Finalized (`Proposed` — Implementation Blocked Pending Human Gate)

### Decision 1 — RBAC Architecture Approach
- **Selected Option:** **Option A — Hybrid DB-Backed Role–Permission Matrix + Permission-Level SoD** *(Code-anchored canonical `permissions` table + configurable `role_permissions` & custom `roles` inside `com.enterprise.tfx.auth`)*.
- **Rejected Alternatives:**
  - *Option B (Retain static `RoleAuthorityRegistry`)* — rejected because it cannot support runtime least-privilege custom roles and couples `auth/` code to every Phase 2–3 module's new permissions.
  - *Option C (Dynamic RBAC + per-user permission overrides / ABAC engine)* — rejected due to audit sprawl, shadow privilege paths, SoD bypass risk, and over-engineering.
- **Rationale:** Balances enterprise operational configurability with strict banking auditability (`ISO/IEC 27001`, NHNN), keeps `auth/` logical DB ownership intact (zero cross-module SQL FKs), preserves `CurrentUserProvider` decoupling for downstream modules, and stays compatible with Wave 7 OIDC (`ADR-0002`).
- **Consequences:** Modifying a role's permissions triggers atomic bulk revocation of active `user_sessions` for affected users so 15-minute Access JWTs never retain stale privileges.
- **Related Documents:** `docs/architecture/adr/ADR-0007-dynamic-rbac-permission-governance.md` (§3.1, §4, §6).
- **Approval Status:** `DECIDED` (architecture direction per user directive); formal ADR promotion & implementation `PENDING HUMAN APPROVAL` (`DEC-RBAC-01`).

### Decision 2 — Role Lifecycle & Role Permission Change Governance
- **Selected Option:**
  1. **Role Lifecycle Separation (`DECIDED`):** Explicitly separate **Role Definition Management** (`ROLE_CREATE`, `ROLE_UPDATE`, `ROLE_DELETE`), **Role Permission Management** (`ROLE_PERMISSION_UPDATE`), and **User-to-Role Assignment** (`USER_ROLE_ASSIGN`).
     - System roles (`is_system = TRUE`, the 7 `V1` roles) can never be deleted, renamed in `code`, or deactivated.
     - `SYSTEM_ADMIN` (`LOCKED_CORE_ADMIN`) cannot lose core governance permissions and can **never** receive `FX_DEAL_*` permissions.
     - `AUDITOR` (`LOCKED_READ_ONLY`) can **never** receive write/mutate/admin permissions.
     - Custom roles (`is_system = FALSE`) start with **0 permissions** (Deny-by-Default) and can only be deleted when `COUNT(user_roles) == 0` across all user statuses (`409 ROLE_IN_USE`).
     - Operational system roles (`FO_TRADER`, `FO_SUPERVISOR`, `MO_RISK`, `BO_OPERATOR`, `FINANCE_VIEWER`) default to `MODIFIABLE_WITH_SOD` — confirmation vs immutable templates is `PENDING HUMAN APPROVAL` (`DEC-RBAC-04`).
  2. **Permission Change Governance (`DECIDED` for MVP / `PENDING HUMAN APPROVAL` for Production):**
     - **Model 1 — Single Administrator** selected for MVP/active-dev (parity with `OD-12` User Management): requires `ROLE_PERMISSION_UPDATE`, mandatory audit `reason` (`3..500` chars), optimistic lock (`roles.version`), Permission-Level SoD across both the role and every assigned user's multi-role union, atomic bulk session revocation, and immutable before/after `audit_events`.
     - **Model 2 — 4-Eyes Maker-Checker** fully specified in `docs/security/rbac-security-governance.md` §3.2 (`role_change_proposals`, `CHECK (reviewed_by <> proposed_by)`, single-pending-proposal unique index, base-version check, revoked-maker block) as the Production Compliance Upgrade Gate (`DEC-RBAC-05`).
- **Related Documents:** `docs/architecture/adr/ADR-0007-dynamic-rbac-permission-governance.md` (§3.2), `docs/security/rbac-security-governance.md` (§1–§3).
- **Approval Status:** Model 1 MVP direction `DECIDED`; `DEC-RBAC-04` (operational system role modifiability) and `DEC-RBAC-05` (Model 2 Production gate) `PENDING HUMAN APPROVAL`.

### Decision 3 — Standardized Permission Catalog
- **Selected Option:** **Standardize 27 canonical `<RESOURCE>_<ACTION>` permissions in this phase** (26 active across Phases 1–3; 1 reserved inactive `ROLE_CHANGE_APPROVE` for Model 2) across 7 resources (`USER`, `ROLE`, `AUDIT`, `SESSION`, `REF_DATA`, `BOOK_STP`, `FX_DEAL`).
- **Key Semantics:**
  - Decomposes legacy coarse `USER_ADMIN`, `SESSION_ADMIN`, `BOOK_STP_ADMIN` into explicit least-privilege permissions (`USER_CREATE`, `USER_UPDATE`, `USER_LOCK`, `USER_PASSWORD_RESET`, `USER_ROLE_ASSIGN`, `SESSION_GLOBAL_READ`, `SESSION_REVOKE`, `BOOK_STP_UPDATE`).
  - Separates `READ` (Desk-scoped Anti-IDOR for `FX_DEAL_READ`) vs `GLOBAL_READ` (`FX_DEAL_GLOBAL_READ`, `SESSION_GLOBAL_READ`).
  - Separates `DELETE` (unused custom roles only: `ROLE_DELETE`) vs `CANCEL` (`FX_DEAL_CANCEL`, `FX_DEAL_CANCEL_BOOKED`); prohibits hard-delete on `USER`, `AUDIT`, `REF_DATA`, `FX_DEAL`.
  - `AUDIT` has strictly `AUDIT_READ` only (zero write/delete permissions).
  - Enforces 7 Permission-Level SoD rules (`SOD-01..07`) verified against all 7 default seeded roles with zero contradictions.
- **Related Documents:** `docs/security/rbac-permission-catalog.md`, `docs/architecture/adr/ADR-0007-dynamic-rbac-permission-governance.md` (§3.3, §7).
- **Approval Status:** Catalog structure `DECIDED` (`Proposed`); legacy `*_ADMIN` cutover vs dual-check transition (`DEC-RBAC-02`) and Phase 2 `REF_DATA_CREATE`/`REF_DATA_UPDATE` default role assignment `PENDING HUMAN APPROVAL`.

---

## C. Current Repository State (Verified `2026-12-16`)

- **Branch:** `feat/new-feature` at commit `02e7028` (synced with `main`, `feat/auth-and-tailwind`, and `origin/*` prior to the uncommitted ADR-0007 doc files below).

### 1. Files Created (Untracked, Documentation Only)
- `docs/architecture/adr/ADR-0007-dynamic-rbac-permission-governance.md`
- `docs/security/rbac-permission-catalog.md`
- `docs/security/rbac-security-governance.md`
- `docs/ai-context/HANDOFF_RBAC_DYNAMIC_CONFIGURATION.md` *(this file)*
- `docs/ai-context/NEXT_SESSION_START.md`

### 2. Files Modified (Uncommitted, Documentation/Governance Only)
- `AGENTS.md` (47 lines, ≤ 65-line rule preserved; added RBAC & SoD guardrail in §4 and RBAC approval gate in §5)
- `docs/architecture/INDEX.md` (registered `ADR-0007` as `Proposed`)
- `docs/security/INDEX.md` (linked `rbac-permission-catalog.md` & `rbac-security-governance.md`)
- `docs/architecture/open-decisions.md` (added `OD-13` tracking `DEC-RBAC-01..05` & `ADR-0008` deferral for `desks`)

### 3. Files Explicitly NOT Modified (Strict Scope Boundary Preserved)
- All `backend/` Java source & test files (0 changes)
- All `frontend/` TypeScript/TSX source & test files (0 changes)
- `backend/src/main/resources/db/migration/V1__init_auth_and_audit.sql` and `V2__add_user_management_columns.sql` (immutable; no `V3` created)
- `docs/architecture/openapi/tfx-v1.yaml` and `frontend/src/api/generated/tfx-v1.d.ts` (0 changes)
- Approved ADRs `ADR-0001..0006` (0 changes)
- `pom.xml`, `backend/pom.xml`, `frontend/package.json`, `.github/workflows/ci.yml` (0 changes)

### 4. Key Existing Source Code Locations Relevant to Dynamic RBAC Implementation
- **Backend RBAC & Auth (`backend/src/main/java/com/enterprise/tfx/auth/`):**
  - `domain/RoleAuthorityRegistry.java` — static 7-role -> 13-authority map (to be replaced/bridged by DB `permissions` + `role_permissions`)
  - `domain/RoleSodPolicy.java` — static role-code SoD validator (to be replaced/extended by `PermissionSodPolicy`)
  - `domain/RoleEntity.java`, `domain/UserEntity.java` (`resolveAuthorities()` currently calls `RoleAuthorityRegistry`)
  - `application/UserManagementService.java`, `application/UserAccessGuard.java`, `application/UserQueryService.java`, `application/UserSessionService.java` (has `revokeAllActiveSessions(userId, ...)`; needs bulk revoke by `roleId`)
  - `api/UserManagementController.java` (currently checks `USER_READ`, `USER_ADMIN`, exposes `/api/v1/users/roles`)
  - `infrastructure/JwtTokenService.java` (embeds `roles` & `authorities` into RS256 Access JWT), `infrastructure/JpaSessionStatusChecker.java` (checks active session + active user per `sid`)
- **Backend Common Security & Audit (`backend/src/main/java/com/enterprise/tfx/`):**
  - `common/security/SecurityConfig.java`, `JwtAuthenticationFilter.java`, `AuthenticatedUser.java`, `CurrentUserProvider.java`
  - `audit/AuditQueryController.java` (`AUDIT_READ`), `audit/AuditEventPublisher`
- **Backend Architecture & JPQL Guard Tests (`backend/src/test/java/com/enterprise/tfx/`):**
  - `ArchitectureBoundaryTest.java` (enforces top-level module DAG & 4-layer `auth` DAG on every `mvn test`)
  - `RepositoryJpqlContractTest.java` (enforces zero hardcoded enum FQCNs in `@Query`)
- **Frontend (`frontend/src/`):**
  - `features/auth/context/AuthProvider.tsx` (`hasAuthority`)
  - `features/users/components/UserRolesTab.tsx` (currently shows read-only authorities)
  - `routes/AppLayout.tsx`, `routes/AppRoutes.tsx`

### 5. Existing Local Environment & Implementation Constraints
- Read `.agents/local-env.md` before running builds/tests:
  - Windows PowerShell 5.1 shell (no `&&`/`||`, use `;`).
  - JVM RAM cap `-Xmx2g`; **NEVER** run Backend and Frontend full test suites concurrently (always sequential via `.\mvnw.cmd -B -o`).
  - **NEVER** auto-start Docker / Testcontainers without asking the user.
  - Zero new Maven or npm dependencies without explicit Human Approval Gate.

---

## D. Security & Architecture Rules (Non-Negotiable)

1. **RBAC Principles:** Hybrid DB-backed RBAC (code-anchored `permissions` catalog + DB `role_permissions` & custom `roles`); Deny-by-Default (new custom roles start with 0 permissions); server-side enforcement only (`@PreAuthorize` + `application/` service guard); zero reliance on frontend checks.
2. **Permission Semantics:** Explicit `<RESOURCE>_<ACTION>` codes (27 canonical codes in `docs/security/rbac-permission-catalog.md`). `FX_DEAL_READ` is `DESK`-scoped (Anti-IDOR); `FX_DEAL_GLOBAL_READ` is cross-desk oversight only. `DELETE` applies only to unassigned custom roles (`ROLE_DELETE`); financial/audit records use `CANCEL` or status lock, never hard-delete. `AUDIT` has strictly `AUDIT_READ`.
3. **Role Governance:** Separate Role Definition vs Role Permissions vs User-Role Assignment. System roles (`is_system = TRUE`) cannot be deleted, renamed, or deactivated. `SYSTEM_ADMIN` (`LOCKED_CORE_ADMIN`) retains non-removable governance floor and **zero `FX_DEAL_*` permissions**; `AUDITOR` (`LOCKED_READ_ONLY`) permits read-only permissions only.
4. **Permission-Level SoD (`SOD-01..07`):** Enforced on **both** single-role permission updates AND multi-role effective permission unions for every user holding a role:
   - `SOD-01`: FX Maker (`CREATE/UPDATE/SUBMIT`) ⊥ FX Checker (`APPROVE/CANCEL_BOOKED`)
   - `SOD-02`: IAM/RBAC/Session Write Admin ⊥ all `FX_DEAL_*`
   - `SOD-03`: `BOOK_STP_UPDATE` ⊥ FX Execution (`CREATE/UPDATE/SUBMIT/APPROVE/CANCEL*`)
   - `SOD-04`: `AUDITOR` / (`AUDIT_READ` + `FX_DEAL_GLOBAL_READ`) ⊥ all write/mutate permissions
   - `SOD-05`: FO Writers ⊥ `FX_DEAL_GLOBAL_READ`
   - `SOD-06`: `REF_DATA_CREATE/UPDATE` ⊥ FX Execution
   - `SOD-07`: Any `DESK`-scoped permission requires ≥ 1 `ACTIVE` desk on the user
5. **Change Workflow & Maker-Checker:**
   - **Model 1 (MVP):** Single `SYSTEM_ADMIN` (`ROLE_PERMISSION_UPDATE`) + mandatory `reason` (`3..500` chars) + optimistic lock (`roles.version`) + affected-user union SoD + atomic bulk session revocation (`user_sessions -> REVOKED`) + atomic `audit_events` diff.
   - **Model 2 (Production Upgrade Spec):** Dedicated `role_change_proposals` aggregate (`PENDING_APPROVAL -> APPROVED|REJECTED|CANCELLED|EXPIRED`), `CHECK (reviewed_by <> proposed_by)`, single-pending unique index, base-version check, and revoked/disabled maker block (`docs/security/rbac-security-governance.md` §3.2).
6. **Audit Requirements:** Immutable `audit_events` (`trg_audit_events_immutable`), masked via `MaskingUtils.sanitizeAuditMetadata(...)`. `SUCCESS` mutations commit in caller `@Transactional`; `DENIED` attempts publish via `Propagation.REQUIRES_NEW`. Mandatory fields: `roleCode`, `beforePermissions`, `afterPermissions`, `addedPermissions`, `removedPermissions`, `reason`, `affectedUsersCount`, `revokedSessionsCount`.
7. **Mandatory Human Approval Gate (`AGENTS.md` §5):** Must PAUSE before altering approved ADRs, `tfx-v1.yaml`, applied migrations, security policies, Permission Catalog, SoD/protected-role rules, Model 1↔Model 2 governance switch, dependencies, CI workflows, or git commit/push/merge.

---

## E. Outstanding Work (In Strict Execution Order)

### 1. Already Finalized (Design Proposals Ready for Review)
- `[DECIDED — Proposed]` Option A Hybrid DB-backed RBAC (`ADR-0007`)
- `[DECIDED — Proposed]` Role Lifecycle separation & protected-role invariants (`rbac-security-governance.md`)
- `[DECIDED — Proposed]` Model 1 Single Admin for MVP + Model 2 Maker-Checker Production spec (`rbac-security-governance.md`)
- `[DECIDED — Proposed]` 27-permission Standardized Catalog + `SOD-01..07` (`rbac-permission-catalog.md`)

### 2. Pending Human Approval (`PENDING HUMAN APPROVAL` — MUST Resolve Before Coding)
1. **`DEC-RBAC-01`:** Approve `ADR-0007` (`Proposed` → `Approved`).
2. **`DEC-RBAC-02` (`RECOMMENDED`: Option T1):** Clean cutover retiring legacy `USER_ADMIN`, `SESSION_ADMIN`, `BOOK_STP_ADMIN` in one atomic PR vs dual-check deprecation window (Option T2).
3. **`DEC-RBAC-03`:** Confirm Flyway version slot — `V3__init_dynamic_rbac.sql` (with `ADR-0005` addendum shifting Idempotency/Outbox to `V4`) OR sequence Dynamic RBAC after Phase 2 (`V5`/`V6`).
4. **`DEC-RBAC-04` (`RECOMMENDED`: `MODIFIABLE_WITH_SOD`):** Confirm whether the 5 operational system roles (`FO_TRADER`, `FO_SUPERVISOR`, `MO_RISK`, `BO_OPERATOR`, `FINANCE_VIEWER`) may have permissions tuned within SoD rules, or must be immutable templates (`LOCKED_TEMPLATE`).
5. **`DEC-RBAC-05` (`RECOMMENDED`: Model 1 now, Model 2 before Production):** Confirm whether Model 2 (4-eyes Maker-Checker) is mandatory before Staging/Production go-live.
6. *(Optional Commit Gate)* Confirm whether to commit the `ADR-0007` documentation bundle before starting implementation.

### 3. Implementation Tasks (DO NOT START Until §E.2 Is Approved)
1. Promote `ADR-0007` to `Approved`, update `docs/architecture/open-decisions.md` (`OD-13`), and (if `DEC-RBAC-03` picks `V3`) record a minor addendum in `ADR-0005`.
2. Produce **Target LLD & Implementation Plan** (exact Flyway DDL/seed SQL, `tfx-v1.yaml` endpoint/schema diff, backend class plan inside `auth/` 4-layer DAG, frontend `features/roles/` component plan).
3. Author Flyway expand-only migration (seed `permissions`, backfill `roles` columns, seed baseline `role_permissions`) — never edit `V1`/`V2`.
4. Update `docs/architecture/openapi/tfx-v1.yaml` (Contract-First) and regenerate `frontend/src/api/generated/tfx-v1.d.ts`.
5. Implement Backend Dynamic RBAC inside `com.enterprise.tfx.auth.*` (`PermissionEntity`, `PermissionRepository`, `PermissionSodPolicy`, `RoleQueryService`, `RoleManagementService`, `RoleManagementController`, `UserSessionService` bulk revocation by `roleId`, fetch-joined `UserEntity` authority loading, startup catalog integrity validator).
6. Implement Frontend `frontend/src/features/roles/` (`rolesApi`, `useRoles`, `RoleManagementPanel`, `RolePermissionMatrix`, `CreateRoleModal`) + update `AppLayout`/`AppRoutes`/`UserRolesTab`.
7. Add & execute comprehensive automated tests (`PermissionSodPolicyTest`, `RoleManagementServiceTest`, `RoleManagementControllerTest`, updated `UserManagement*Test`, `ArchitectureBoundaryTest`, `RepositoryJpqlContractTest`, Vitest UI tests) and full sequential `.\mvnw.cmd -B -o package`.
8. Run local manual QA (`.\run-test.cmd`) and sync `docs/HANDOFF.md` & `docs/refactoring/*`.

---

## F. Implementation Constraints & Regression Risks

- **Database / Flyway:** Never edit applied `V1`/`V2`; zero cross-module SQL FKs (`backend/AGENTS.md` §1); all new tables (`permissions`, `role_permissions`) belong strictly to `auth`; beware PostgreSQL 18.7 vs Flyway 10.20 warning (`RSK-04`) and local `neondb_owner` vs `tfx_app` role (`DEC-03`).
- **OpenAPI Compatibility:** Contract-First (`ADR-0006`). Keep `/api/v1/users/roles` backward-compatible; extend `RoleSummaryResponse` additively; never hand-edit `frontend/src/api/generated/tfx-v1.d.ts`.
- **Backend Authorization & Architecture:** Must pass `ArchitectureBoundaryTest` (zero `api -> infrastructure`, zero `infrastructure -> application`, zero `HttpStatus` in `domain`, zero `audit -> auth` imports) and `RepositoryJpqlContractTest` (zero hardcoded enum FQCNs in `@Query`). Avoid N+1 queries when loading `users -> roles -> permissions` during login/refresh. Always call `saveAndFlush(...)` before mapping DTOs containing `@Version`.
- **Frontend Integration:** Keep zero new npm dependencies (unless separately approved via `DEC-05`); follow `frontend/AGENTS.md` (in-memory JWT only, `toProblemDetail` error normalization, no unvalidated `as` casts, standalone `features/roles/` with zero cross-feature internal imports).
- **Existing Tests & Regression Risks:**
  - `AuthControllerTest` asserts `FORBIDDEN_DESK_SCOPE` on unauthorized session revocation — preserve error semantics.
  - Changing `USER_ADMIN` / `SESSION_ADMIN` in `UserManagementController` / `UserSessionService` (under `DEC-RBAC-02` Option T1) requires coordinated updates across `UserManagementControllerTest`, `AuthControllerTest`, `UserManagementServiceTest`, `UserSessionServiceTest`, and Frontend `hasAuthority(...)` checks.
  - No Testcontainers PostgreSQL currently installed (`RSK-01`): JPQL bulk-revocation queries and `FOR UPDATE` locks must be tested carefully and verified against live PostgreSQL during local QA.
- **Unresolved Uncertainty Recorded Explicitly:**
  - Exact Flyway version sequence vs Phase 2 (`V3` Idempotency/Outbox vs Dynamic RBAC) depends on business priority (`DEC-RBAC-03`).
  - Whether `REF_DATA_CREATE`/`REF_DATA_UPDATE` belong to `SYSTEM_ADMIN` or a dedicated `REF_DATA_ADMIN` / `BO_OPERATOR` role in Phase 2 is intentionally left `None (Explicit grant in Phase 2 — PENDING HUMAN APPROVAL)`.

---

## G. Next Agent Instructions (Step-by-Step)

1. **Bootstrap & Verify State (Read-Only First):**
   - Run `git status --short` and `git branch --show-current`.
   - Read `AGENTS.md`, this handoff (`docs/ai-context/HANDOFF_RBAC_DYNAMIC_CONFIGURATION.md`), `docs/architecture/adr/ADR-0007-dynamic-rbac-permission-governance.md`, `docs/security/rbac-permission-catalog.md`, `docs/security/rbac-security-governance.md`, and `.agents/local-env.md`.
2. **Confirm Human Approvals (`DEC-RBAC-01..05`):**
   - Present the 5 compact `PENDING HUMAN APPROVAL` questions (`DEC-RBAC-01..05`) clearly to the user if they have not already answered them in their opening prompt.
   - **STOP** and wait for explicit approval before editing `tfx-v1.yaml`, creating any Flyway SQL migration, changing `ADR-0005`, or writing Java/TypeScript code.
3. **Upon Approval — Execute Target LLD & Implementation Plan:**
   - Update `ADR-0007` status to `Approved` and update `docs/architecture/open-decisions.md` (`OD-13`).
   - Load `backend/AGENTS.md`, `frontend/AGENTS.md`, `.agents/skills/karpathy-guidelines/SKILL.md`, and `.agents/skills/ponytail-enterprise/SKILL.md` before writing code.
   - Follow §E.3 sequentially (Flyway -> OpenAPI + regenerate TS types -> Backend `auth/` + unit/slice tests -> Frontend `features/roles/` + Vitest -> sequential `.\mvnw.cmd -B -o package`).
4. **Verify Before Declaring Done:**
   - Load `.agents/skills/verification-before-completion/SKILL.md`; execute narrow tests first, then sequential full Backend + Frontend checks; report exact commands and observed pass counts truthfully.
