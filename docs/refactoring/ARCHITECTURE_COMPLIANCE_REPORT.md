# Post-Refactoring Architecture Compliance Report (`docs/refactoring/ARCHITECTURE_COMPLIANCE_REPORT.md`)

- **Date:** `2026-12-16`
- **Reference Baseline:** `CONSOLIDATED_ARCHITECTURE_ASSESSMENT.md` (cross-validated Report A + Report B)
- **Target Specification:** `docs/refactoring/TARGET_ARCHITECTURE.md` & `docs/refactoring/MODULE_DEPENDENCY_MATRIX.md`

---

## 1. Compliance Matrix (Markdown Governance vs Actual Source Code)

| # | Rule / Governance Reference | Pre-Refactoring Status | Post-Refactoring Status | Evidence & Verification |
|---|---|---|---|---|
| 1 | `AGENTS.md` L3 — Root constitution ≤ 65 lines | COMPLIANT (44 lines) | **COMPLIANT (46 lines)** | Checked after Phase 6 update; zero instruction dilution. |
| 2 | `docs/security/security-baseline.md` & `AGENTS.md` §1 — Zero unmasked PII in `audit_events` (`C-01`) | **NON-COMPLIANT** (`fullName` raw in `USER_UPDATED`) | **COMPLIANT** | `MaskingUtils.sanitizeAuditMetadata` masks `fullName`, person-name keys, and confidential IDs; verified by `MaskingUtilsTest` & `UserManagementServiceTest`. |
| 3 | `backend/AGENTS.md` §1 — Acyclic 4-layer `auth` DAG (`infrastructure` must not import `application`) | **NON-COMPLIANT** (`JwtTokenService` ↔ `auth.application.JwtTokenProvider`) | **COMPLIANT** | Moved `JwtTokenProvider` & created `AuthSettings` in `auth.domain/`; verified by `ArchitectureBoundaryTest#authInfrastructureNeverDependsOnApiOrApplicationEliminatingLayerCycles`. |
| 4 | `backend/AGENTS.md` §1 — `auth.api` must not depend on `auth.infrastructure` | **NON-COMPLIANT** (`AuthController`, `UserManagementController`, `ClientContextResolver`) | **COMPLIANT** | Moved `ClientMetadataSanitizer` & `RefreshTokenCookieHelper` into `auth.api/`; verified by `ArchitectureBoundaryTest#authApiLayerNeverDependsOnAuthInfrastructureOrRepositories`. |
| 5 | `backend/AGENTS.md` §1 — `auth.domain` free of Spring Web/HTTP (`HttpStatus`) | **NON-COMPLIANT** (11 exceptions + `UserSortField` imported `HttpStatus`) | **COMPLIANT** | Introduced `DomainErrorCategory`; zero `org.springframework.http`/`web` imports in `auth.domain`; verified by `ArchitectureBoundaryTest#authDomainLayerIsFreeOfWebAndOuterLayerDependencies`. |
| 6 | `backend/AGENTS.md` §1 — `common/` free of business rules & module imports | COMPLIANT | **COMPLIANT** | Verified by `ArchitectureBoundaryTest#commonModuleNeverDependsOnBusinessModules`. |
| 7 | `backend/AGENTS.md` §1 & `ADR-0001` — `audit/` independent of `auth/` (main & test — `ADD-03`) | **PARTIALLY COMPLIANT** (test imported `auth.domain`/`infrastructure`) | **COMPLIANT** | `AuditQueryControllerTest` refactored to `StubJwtTokenVerifier`; verified by `ArchitectureBoundaryTest#auditModuleMainAndTestsNeverDependOnAuthOrOtherBusinessModules`. |
| 8 | `backend/AGENTS.md` §1 L23 — Zero cross-module SQL Foreign Keys or repository imports | COMPLIANT | **COMPLIANT** | `V1`/`V2` untouched; `auth` remains cohesive owner of `users`/`roles`/`desks`/`user_sessions`; zero cross-module repository imports. |
| 9 | `backend/AGENTS.md` §2 — No hardcoded enum FQCNs in JPQL (`ADD-01`) | **NON-COMPLIANT** (`UserRepository`, `UserSessionRepository`) | **COMPLIANT** | Replaced with `@Param` enum bindings; enforced by `RepositoryJpqlContractTest`. |
| 10 | `backend/AGENTS.md` §2 — Accurate `@Version` returned after mutation (`ADD-02`) | **PARTIALLY COMPLIANT** (`save` vs `saveAndFlush`) | **COMPLIANT** | `updateUserRoles`, `lockUser`, `unlockUser`, `resetUserPassword` use `saveAndFlush`; verified by `UserManagementServiceTest`. |
| 11 | `backend/AGENTS.md` L18 vs L51 — Response DTO package consistency | **CONFLICTED DOC** | **COMPLIANT (RESOLVED)** | Reconciled in `backend/AGENTS.md` §1, §2, §5 (`api/` for Request DTOs; `application/` for service Response DTOs). |
| 12 | `frontend/AGENTS.md` §1 — Feature-based organization including standalone `features/audit/` | **PARTIALLY COMPLIANT** (audit coupled inside `features/users/`) | **COMPLIANT** | Created `frontend/src/features/audit/` (`types.ts`, `auditApi.ts`, `useAuditEvents.ts`, `AuditEventsTable.tsx`, tests) and removed audit logic from `features/users/`. |
| 13 | `frontend/AGENTS.md` §2 — Server-state hooks & decomposed components (no God modal) | **PARTIALLY COMPLIANT** (`UserDetailModal.tsx` 982L / 21 `useState`) | **COMPLIANT** | Decomposed `UserDetailModal` → 200L / 3 `useState` + 4 tab components + `AuditEventsTable`; extracted `useSessions`, `useUserDirectory`, `useUserDetail`, `useAuditEvents`. |
| 14 | `frontend/AGENTS.md` §2 — Never swallow network errors; RFC 7807 `ErrorBanner` | **NON-COMPLIANT** (10+ silent catch blocks) | **COMPLIANT** | Centralized `toProblemDetail`, `createNetworkProblem`, `createClientValidationProblem`; all user/auth/audit catches now surface structured `ErrorBanner`s. |
| 15 | `frontend/AGENTS.md` §2 — Strict TypeScript without unvalidated `as` casts | **PARTIALLY COMPLIANT** (`UserManagementPanel.tsx`) | **COMPLIANT** | Replaced casts with runtime-validated `parseUserStatusFilter` & `parseUserSortOption`; `tsc --noEmit` 0 errors. |
| 16 | `README.md`, `docs/HANDOFF.md`, `docs/architecture/INDEX.md`, `local-manual-test-guide.md` accuracy | **NON-COMPLIANT** (stale starter-kit boilerplate, wrong counts, broken `docs-preview/` ref) | **COMPLIANT** | All 4 docs synchronized with post-refactoring reality. |
| 17 | `docs/architecture/adr/ADR-0004` — Package reference `com.enterprise.tfx.fxdeal.domain.port` vs `com.enterprise.tfx.limit` | **PARTIALLY COMPLIANT** (doc text drift) | **DEFERRED (GATE 5)** | Approved ADRs require explicit human approval to edit (`AGENTS.md` §5); logged in `REFACTORING_RISK_REGISTER.md`. |
| 18 | `docs/architecture/open-decisions.md` `OD-06` — `DeskScopeGuard` in `common/security` | **DEFERRED TO PHASE 2/3** | **DEFERRED TO PHASE 2/3** | No FX/Book endpoints exist yet in Phase 1; scheduled cleanly for Phase 2 (`referencedata/`) & Phase 3 (`fxdeal/`). |

---

## 2. Structural Health Metrics (Before vs After)

| Metric | Before | After | Improvement |
|---|---:|---:|---|
| Inter-layer circular dependencies (Backend) | 1 (`auth.application <-> auth.infrastructure`) | **0** | Eliminated & guarded by `ArchitectureBoundaryTest` |
| `auth.api -> auth.infrastructure` imports | 3 classes | **0** | Eliminated & guarded |
| `org.springframework.http.HttpStatus` imports in `auth.domain` | 12 classes | **0** | Eliminated & guarded |
| `audit` test imports of `auth.*` | 4 imports (`AuditQueryControllerTest`) | **0** | Eliminated & guarded |
| Hardcoded JPQL enum FQCNs | 3 occurrences | **0** | Eliminated & guarded by `RepositoryJpqlContractTest` |
| `UserManagementService.java` LOC | 852 lines | **518 lines** | -39% (queries/guards/audit extracted) |
| `AuthService.java` LOC | 575 lines | **385 lines** | -33% (audit facade + `AuthSettings` port) |
| `UserDetailModal.tsx` LOC / `useState` count | 982 lines / 21 `useState` | **200 lines / 3 `useState`** | -80% LOC / -86% state hooks |
| Frontend swallowed non-`ApiProblemError` catches | 11 locations | **0** | 100% normalized via `toProblemDetail` |
| Internal Java class names leaked to Frontend UI | 1 (`RoleAuthorityRegistry`) | **0** | Removed from `UserRolesTab` |
