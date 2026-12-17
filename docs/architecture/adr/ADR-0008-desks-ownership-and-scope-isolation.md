# ADR-0008: `desks` Ownership and Desk-Scoped Data Isolation Boundary

- **Status:** `Accepted` *(Approved `2026-12-17` via Human Approval Gate)*
- **Date:** `2026-12-17`
- **Owner:** `Software Architect / Security Architect`
- **State Label:** `[CURRENT]`

## 1. Context & Problem Statement
In Phase 1 (`V1__init_auth_and_audit.sql`), the `desks` table and `user_desks` join table were created inside the `auth/` module to establish the Front Office Anti-IDOR isolation boundary (`BR-IDOR-01`, `OD-06`) and embed `deskIds` inside RS256 Access JWTs (`ADR-0002`, `ADR-0007` `SOD-07`).

In Phase 2 (`V5__init_reference_data.sql`) and Phase 3 (`V6__init_fx_deals.sql`), `referencedata/` owns trading `books` (each belonging to a `desk_id`) and `fxdeal/` owns `fx_deals` (isolated by `desk_id`). Under `ADR-0001` and `docs/architecture/module-dependency-matrix.md`:
- Cross-module SQL `FOREIGN KEY` constraints and direct cross-module repository imports are **FORBIDDEN**.
- `auth/` cannot depend on `referencedata/`, and neither `referencedata/` nor `fxdeal/` may import `auth.*` internals.

We must lock single-writer ownership of `desks` and define the exact cross-module read and authorization boundary without breaking `V1` migrations or creating module dependency cycles.

## 2. Decision Drivers (NFRs & Constraints)
- **Security / Compliance:** Strict Desk-level Anti-IDOR (`BR-IDOR-01`) for `FO_TRADER` and `FO_SUPERVISOR`; transparent cross-desk oversight ONLY for explicit `GLOBAL` authorities (`FX_DEAL_GLOBAL_READ`, `BOOK_STP_UPDATE`); `DENIED` audit logging on cross-desk access attempts.
- **Data Integrity / Expand-and-Contract:** Zero edits to applied `V1..V3` migrations; preserve `user_desks -> desks` FK integrity inside `auth/`; prevent cross-module SQL FKs from `books` or `fx_deals` to `desks`.
- **Modularity & Minimal Blast Radius (`ADR-0001`):** Maintain strict acyclic module DAG enforced by `ArchitectureBoundaryTest`; avoid duplicating desk tables or rewriting Phase 1 IAM services.

## 3. Options Considered
### Option 1: Retain `desks` Single-Writer Ownership in `auth/` + Read-Only `DeskLookupPort` & Centralized `DeskScopeGuard` in `common.security`
- **Pros:**
  - Zero destructive migration changes to `V1` (`user_desks -> desks`) and zero rewrite of Phase 1 `AuthService`, `UserManagementService`, `RoleManagementService`, or `PermissionSodPolicy` (`SOD-07`).
  - Mirrors the proven Phase 1 SPI pattern (`common.security.JwtTokenVerifier` and `SessionStatusChecker` implemented in `auth.infrastructure`).
  - Preserves strict acyclic dependency graph: `common.security` defines `DeskReference`, `DeskLookupPort`, and `DeskScopeGuard`; `auth.infrastructure.JpaDeskLookupAdapter` implements `DeskLookupPort`; `referencedata/` and `fxdeal/` depend ONLY on `common.security`.
  - `referencedata.books` and `fxdeal.fx_deals` store logical `desk_id` (validated through `DeskLookupPort`) plus `desk_code` projection, keeping future microservice extraction clean.
- **Cons / Risks:**
  - If Desk creation/renaming UI is introduced post-MVP, desk lifecycle administration stays in `auth/` (IAM Org Scope) and propagates `desk_code` updates via domain events or lookup rather than SQL joins.

### Option 2: Transfer `desks` Table Ownership from `auth/` to `referencedata/`
- **Pros:** Groups `desks` physically alongside `books` and `counterparties`.
- **Cons / Risks:** Requires dropping `user_desks -> desks` FK in PostgreSQL, stripping `DeskEntity` from `UserEntity`, refactoring `AuthService`, `UserManagementService`, `RoleManagementService`, `DevUserSeeder`, and all Phase 1 tests, and introducing cross-module lookup latency on every login/token refresh.

### Option 3: Maintain Duplicated `auth.desks` and `referencedata.trading_desks` Tables
- **Pros:** Complete physical isolation.
- **Cons / Risks:** Unjustified data duplication, dual-write drift risk, and operational complexity in an MVP Modular Monolith.

## 4. Decision
Adopt **Option 1**:
1. **`auth/` retains single-writer ownership of `desks`** (`V1`) as the canonical IAM Organizational Scope & Anti-IDOR boundary.
2. **`common.security` defines the cross-module Desk contract:**
   - `DeskReference` — immutable value record (`deskId`, `code`, `name`, `legalEntityCode`, `status`, `isActive()`).
   - `DeskLookupPort` — read-only port (`findById(UUID)`, `findAllActive()`, `findAll()`) implemented by `auth.infrastructure.JpaDeskLookupAdapter`.
   - `DeskScopeGuard` — centralized Anti-IDOR policy enforcing:
     - **Desk-scoped writes (`FX_DEAL_CREATE`, `FX_DEAL_UPDATE`, `FX_DEAL_SUBMIT`, `FX_DEAL_APPROVE`, `FX_DEAL_CANCEL`, `FX_DEAL_CANCEL_BOOKED`):** strictly require `currentUser.hasDesk(deskId)` (never bypassed by oversight permissions).
     - **Scoped vs. Global reads:**
       - `fxdeal/` reads (`GET /api/v1/fx-deals`, `GET /api/v1/fx-deals/{dealId}`) allow cross-desk visibility ONLY when the caller holds `FX_DEAL_GLOBAL_READ`; otherwise strictly restrict to `currentUser.deskIds()`.
       - `referencedata/` book listing (`GET /api/v1/reference-data/books`) allows cross-desk visibility ONLY when the caller holds an oversight/admin authority (`FX_DEAL_GLOBAL_READ`, `BOOK_STP_UPDATE`, `REF_DATA_CREATE`, or `REF_DATA_UPDATE`); Front Office callers are strictly filtered to `currentUser.deskIds()`.
     - **Violations:** Throw `ForbiddenScopeException` (`403 FORBIDDEN_DESK_SCOPE`), and application services emit a `DENIED` audit event via `AuditEventPublisher.publishIndependent(...)` (`REQUIRES_NEW`).
3. **`referencedata/` (`books`) and `fxdeal/` (`fx_deals`) reference desks logically:**
   - Store `desk_id UUID NOT NULL` (logical reference, **zero cross-module SQL `FOREIGN KEY`**) and `desk_code VARCHAR(32) NOT NULL`.
   - Validate desk existence/active status through `DeskLookupPort` whenever binding or resolving desk ownership.

## 5. Consequences & Migration Plan
- **Trade-offs:** Desk code immutability is assumed in MVP; any future desk rename must publish an outbox event to sync `books.desk_code` and `fx_deals.desk_code` projections.
- **Rollback / Compatibility:** 100% backward-compatible with `V1..V3` and all Phase 1 tests; no schema rollback required.
- **Follow-up tasks:**
  - Implement `DeskReference`, `DeskLookupPort`, `DeskScopeGuard` in `common.security` and `JpaDeskLookupAdapter` in `auth.infrastructure`.
  - Enforce `DeskScopeGuard` across `referencedata/` (`V5`) and `fxdeal/` (`V6`) services.
  - Sync `docs/architecture/INDEX.md`, `docs/architecture/open-decisions.md` (`OD-13`), and `docs/architecture/module-dependency-matrix.md`.
