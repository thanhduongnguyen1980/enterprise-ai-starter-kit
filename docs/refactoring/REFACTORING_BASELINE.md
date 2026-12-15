# REFACTORING BASELINE (`docs/refactoring/REFACTORING_BASELINE.md`)

- **Date:** `2026-12-16`
- **Repository:** `d:\enterprise-ai-starter-kit` (`Treasury FX Engine — TFX`)
- **Purpose:** Pre-refactoring verified baseline captured before any source code or Markdown modification.

---

## 1. Git State (Pre-Flight Verified)
- **Active Branch:** `feat/new-feature` (NOT switched; kept intact)
- **HEAD Commit:** `78a838a` (`chore: remove docs-preview directory from repository`)
- **Recent History:**
  - `78a838a` `chore: remove docs-preview directory from repository` *(note: `docs-preview/` was removed by the developer prior to Phase 0)*
  - `7fe8578` `docs(handoff): update Phase 1 + user management summary and add stop-test.cmd`
  - `a9d9af4` `feat(users): implement admin user management API, Flyway V2, audit query, and React UI`
- **Working Tree (`git status --short`):** Clean (0 modified, 0 staged, 0 untracked tracked-scope files)
- **Preserved Ignored/Untracked Local Directories & Files (MUST NOT overwrite or delete):**
  - `.agents/local-env.md` (gitignored)
  - `.env` (gitignored — NOT read for secret hygiene)
  - `.vscode/` (gitignored)
  - `.github/modernize/` (ignored via internal `.gitignore`)
  - `backend/.github/modernize/` (ignored via internal `.gitignore`)

---

## 2. Toolchain & Environment Configuration
- **Java:** Java `17.0.11` (Maven Wrapper `mvnw.cmd`, JVM capped at `-Xmx2g` via `.mvn/jvm.config`, Surefire `-Xmx1g -javaagent:byte-buddy-agent`)
- **Node / npm:** Verified working through Maven Wrapper (`frontend/pom.xml` via `maven-antrun-plugin:3.1.0`)
- **Backend Run Command:** `.\mvnw.cmd -pl backend spring-boot:run` (port `8080`, connects to PostgreSQL via `.env`)
- **Frontend Run Command:** `.\mvnw.cmd -pl frontend validate -Pdev` (port `5173`, Vite proxy `/api -> http://localhost:8080`)
- **Sequential Full Build/Test Command:** `.\mvnw.cmd -B -o test` / `.\mvnw.cmd -B -o package` (respecting `.agents/local-env.md` — never run BE and FE full test suites concurrently)

---

## 3. Baseline Build & Test Status (Verified Before Any Edit)

| Module | Command Executed | Exit Code | Result | Duration |
|---|---|---|---|---|
| **Backend** | `.\mvnw.cmd -B -o -pl backend test` | `0` | **53/53 PASS** (17 test classes: 4 `@WebMvcTest`, 13 Unit tests; 0 Failures, 0 Errors, 0 Skipped) | `28.263 s` |
| **Frontend** | `.\mvnw.cmd -B -o -pl frontend package` | `0` | `tsc --noEmit` (0 errors), `eslint src` (0 errors), `vitest run` (**8/8 files, 18/18 tests PASS**), `vite build` (`46 modules`, `dist/` built cleanly) | `36.386 s` |

---

## 4. Critical Capabilities Protected Against Regression
1. **Authentication & Session Security (`/api/v1/auth/*` — 8 endpoints):**
   - BCrypt (cost 12) login with timing-attack guard & 5-attempt/15-min lockout (`423 AUTH_ACCOUNT_LOCKED`)
   - RS256 Access JWT (15m, in-memory RAM on FE, zero `localStorage`), Rotating HttpOnly Refresh Cookie (`tfx_rt`, 8h, `SameSite=Strict`), `FOR UPDATE` rotation + `family_id` reuse detection (`401 AUTH_TOKEN_REUSE_DETECTED`)
   - Forced first-login password change (`403 AUTH_PASSWORD_CHANGE_REQUIRED` via `JwtAuthenticationFilter` + `PasswordChangeAllowedEndpoints`)
   - Self-session listing, revocation (owner or `SESSION_ADMIN`), `logout`, `logout-all`
2. **Admin User Management (`/api/v1/users/**` — 11 endpoints):**
   - Paginated directory search/filter/sort (`UserSearchRepository`), `SYSTEM_ADMIN` full write vs `AUDITOR` read-only (`USER_READ`)
   - User creation & password reset with 16-char 24h temporary password (`Cache-Control: no-store`)
   - Role SoD (`RoleSodPolicy`), active desk requirements, self-protection, pessimistic-locked last-admin protection (`FOR UPDATE`), optimistic locking (`@Version`), immediate session revocation
3. **Immutable Audit Trail (`GET /api/v1/audit-events` + `AuditEventPublisher`):**
   - Append-only `audit_events` (`REQUIRED` and `REQUIRES_NEW` publish modes) protected by PostgreSQL trigger `trg_audit_events_immutable`
4. **Pre-Trade Limit Hook (`com.enterprise.tfx.limit.*`):**
   - `PreTradeLimitPort` + `NoOpPreTradeLimitAdapter` returning explicit `SKIPPED_MVP` (`ADR-0004`)

---

## 5. Known Pre-Existing Issues (Recorded Prior to Refactoring)
1. **`C-01` (Critical — PII Masking):** `UserManagementService.updateUser()` logs `fullName` unmasked in `audit_events.redacted_diff`; `MaskingUtils.redactMap()` masks `email` and restricted keys only, not `fullName` / phone / national ID.
2. **`ADD-01` (High — JPQL Hardcoded FQCN):** `UserRepository` (L35) and `UserSessionRepository` (L32, L34, L42) hardcode `com.enterprise.tfx.auth.domain.{UserStatus,SessionStatus}.ACTIVE` in JPQL strings.
3. **`ADD-02` (High — Hibernate Flush / `@Version`):** `UserManagementService` uses `save()` (without flush) in `updateUserRoles`, `lockUser`, `unlockUser`, `resetUserPassword` while synchronously returning `AdminUserDetailResponse.from(user, ...)` carrying `user.getVersion()` (inconsistent with `createUser`/`updateUser` which use `saveAndFlush()`).
4. **`ADD-03` (High — Test Boundary Leakage):** `AuditQueryControllerTest` imports `auth.domain.RoleAuthorityRegistry` and `auth.infrastructure.{AuthProperties, AuthSecurityConfig, JwtTokenService}`.
5. **Architectural & Structural Issues (`H-01..H-08`, `M-01..M-08`):** Sub-package cycle `auth.application <-> auth.infrastructure`; `auth.domain` importing `org.springframework.http.HttpStatus` (12 files); `auth.api` injecting `auth.infrastructure` HTTP helpers; God Services (`UserManagementService` 852L, `AuthService` 575L); Frontend God Component (`UserDetailModal.tsx` 982L / 21 `useState`); Audit UI/API embedded inside `features/users/`; Frontend swallowed network errors & double `logout()` call; stale Markdown docs (`README.md`, `HANDOFF.md`, `open-decisions.md` `OD-06`, `backend/AGENTS.md` L18 vs L51); hardcoded Neon fallback URL in `application.yml`; CI missing security scans & OpenAPI drift verification.

---

## 6. Testing Environment Limitations
- **No Embedded DB or Testcontainers Dependency in `backend/pom.xml`:** Only `org.postgresql:postgresql` runtime driver is declared. Adding H2 or Testcontainers requires a separate Human Approval Gate per Phase II.6 (`Dependencies`), and Docker auto-start is restricted by `.agents/local-env.md`.
- **No Network Access in Sandbox:** External Neon PostgreSQL cannot be queried from sandboxed test runs; tests run strictly offline (`-o`).
- **No ArchUnit / TanStack Query / React Router Dependencies:** Zero new third-party dependencies will be added during this refactoring without explicit separate approval; structural governance will use zero-dependency JUnit 5 architecture verification tests instead.
