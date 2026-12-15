# Project Handover Summary — Phase 1 + User Management (`docs/HANDOFF.md`)

- **Project:** Treasury FX Engine (`TFX`) — Base Package `com.enterprise.tfx`
- **Last Updated:** `2026-12-16`
- **Current Stage:** **`Phase 1 + User Management (V2) + Architecture Remediation Completed`** -> Next: **`Phase 2 (Idempotency & Outbox V3, Reference Data + Book STP Config V4, BusinessDayCalculator)`**
- **Confirmed MVP Scope:** FX Spot only (extensible legs schema), 4-eyes Maker-Checker mandatory by default + optional Book-level STP when configured, Built-in Auth Option A (RS256 RAM JWT + Rotating `HttpOnly` Refresh Cookie), architecture-ready `PreTradeLimitPort` (`SKIPPED_MVP`, engine deferred to Wave 2B), `ISO/IEC 27001` + NHNN controls (`PCI-DSS` removed), Anti-IDOR scoped to same `DESK`.
- **Important Scope Boundary Maintained:** Zero FX deal / trading code implemented in Phase 1.

---

## 1. Completed Work & Core Files / Packages (Phase 0 + Phase 1)

### A. SSOT, ADRs & OpenAPI 3.1 Contract
- `project-profile.yaml` — `lifecycle_stage: "active-dev"`, `maker_checker_required: true`, `ISO/IEC 27001` + NHNN (`PCI-DSS` removed), `architecture.style: "Modular Monolith"`.
- `docs/architecture/adr/ADR-0001..0006` — 6 Approved ADRs (do NOT alter without human approval per `AGENTS.md` Gate 5).
- `docs/architecture/open-decisions.md` — `OD-01..OD-06`, **`OD-10` (Neon Flyway Direct Endpoint)**, **`OD-11` (Tailwind CSS v4 + JDK 17 RS256 JWT)**, and **`OD-12` (Admin User Management & Flyway V2 Numbering)** are **Closed**. `OD-07` defaulted; `OD-08`/`OD-09` post-MVP.
- `docs/architecture/openapi/tfx-v1.yaml` — Locked Contract-First OpenAPI 3.1 specification (8 `/api/v1/auth/*` endpoints including `/change-password`, 11 `/api/v1/users/**` endpoints, and `GET /api/v1/audit-events` match implementation 100%).
- `frontend/src/api/generated/tfx-v1.d.ts` — Auto-generated strict TypeScript types (**never hand-edit**; regenerate via `.\mvnw.cmd -pl frontend validate -Popenapi` or `npm --prefix frontend run generate:openapi`).
- `frontend/AGENTS.md` — Updated with concise **Tailwind CSS v4 Styling Conventions**.
- `docs/operations/local-manual-test-guide.md` & `docs/operations/INDEX.md` — Active local testing runbook (`TC-01..TC-10`) and unified Maven commands.

### B. Backend (`backend/` — Java 17 / Spring Boot 3.4.5 / PostgreSQL + Flyway)
- **Migration (`backend/src/main/resources/db/migration/`):**
  - `V1__init_auth_and_audit.sql` — Creates `desks`, `roles`, `users`, `user_roles`, `user_desks`, `user_sessions`, `audit_events` (`JSONB` `redacted_diff`, `CHAR(64)` `refresh_token_hash`), trigger `trg_audit_events_immutable` blocking `UPDATE`/`DELETE` on `audit_events` (plus `tfx_app` privilege guard), and seeds 7 canonical roles + 2 desks (`FX_HCM`, `FX_HN`). **Zero passwords in SQL migrations.**
  - `V2__add_user_management_columns.sql` — Expand-and-contract migration adding `locked_at_utc`, `locked_by`, `locked_reason`, `must_change_password DEFAULT FALSE`, `temp_password_expires_at_utc`, `password_changed_at_utc`, `created_by`, `updated_by`, `CHECK` constraints, `uq_users_email_lower`, and directory/lock indexes on `users`.
- **Common Infrastructure (`com.enterprise.tfx.common.*`):**
  - `common/api/` — `GlobalExceptionHandler` (`@Order(HIGHEST_PRECEDENCE)`, maps `DomainErrorCategory` to HTTP status, handles `MethodArgumentTypeMismatchException` & `HandlerMethodValidationException` -> `400 VALIDATION_ERROR`), `ProblemDetailFactory`, `DomainErrorCategory` (HTTP-free enum for domain layer), `ErrorCode` interface, `CommonErrorCode`, `FieldValidationError`, `PageResponse<T>`, typed domain exceptions.
  - `common/security/` —
    - `SecurityConfig` — deny-by-default `SecurityFilterChain`, explicit CORS for React (`allowCredentials=true`), registers `JwtAuthenticationFilter` directly inside the filter chain (avoids double servlet registration), disables Spring Boot auto-generated default password (`disabledDefaultUserDetailsService`), emits RFC 7807 on `401/403` via package-private `SecurityProblemWriter`.
    - `JwtAuthenticationFilter`, `JwtTokenVerifier`, `SessionStatusChecker`, `PasswordChangeAllowedEndpoints` (verifies active session + active user per `sid` claim so logout / token reuse / admin lock revokes Access JWTs immediately, and blocks APIs with `403 AUTH_PASSWORD_CHANGE_REQUIRED` while `mustChangePassword=true`).
    - `AuthenticatedUser` (includes `UUID sessionId` & `boolean mustChangePassword` with backwards-compatible constructors), `CurrentUserProvider`, `SecurityContextCurrentUserProvider`, `PublicEndpoint`, `PublicEndpoints`.
  - `common/observability/` — `TraceCorrelationFilter` (W3C `traceparent` + `X-Trace-Id` + `resolveCurrentTraceId(...)`), `MaskingUtils` (recursively masks emails, person-name fields such as `fullName`, confidential identifiers, and redacts restricted secret/token keys in audit metadata).
  - `common/config/` — `ClockConfig` (UTC), `JacksonConfig`.
- **Auth & User Management Module (`com.enterprise.tfx.auth.*` — Option A per `ADR-0002`, strict acyclic 4-layer DAG verified by `ArchitectureBoundaryTest`):**
  - `auth/domain/` — `UserEntity` (`@Version` left `null` for new inserts; domain transitions for profile update, admin lock/unlock, temp password, change password), `UserSessionEntity` (`Persistable<UUID>`), `RoleEntity`, `DeskEntity`, `UserStatus`, `UserLockType`, `UserSortField`, `SessionStatus`, `RoleAuthorityRegistry` (deterministic RBAC + SoD mapping for all 7 roles), `RoleSodPolicy`, `TemporaryPasswordGenerator`, `PasswordPolicyValidator`, `JwtTokenProvider` (domain port), `AuthSettings` (pure config port), `AuthErrorCode`, `UserManagementErrorCode`, and HTTP-free domain exceptions (`DomainErrorCategory`).
  - `auth/application/` — `AuthService` (BCrypt timing-attack equalization, 5-attempt / 15-min lockout with `noRollbackFor`, refresh rotation with `PESSIMISTIC_WRITE` `FOR UPDATE` + `family_id` reuse revocation, `changePassword` + temp password expiry check), `UserSessionService` (profile, session list/revoke with owner/`SESSION_ADMIN` Anti-IDOR, shared `revokeAllActiveSessions`), `UserQueryService` (read-only directory search, user detail, role/desk catalogs, target user sessions), `UserManagementService` (UC01–UC05 command mutations using `saveAndFlush` before returning updated `@Version`), `UserAccessGuard` (shared RBAC/version/role/desk/last-admin guards), `AuthAuditLogger`, `AuthAuditHelper`, `AuthTokenResult`, `ClientContext`, immutable Response DTO records.
  - `auth/infrastructure/` — `AuthSecurityConfig` (`BCryptPasswordEncoder(12)`, `PublicEndpoints`, `PasswordChangeAllowedEndpoints`), `JwtTokenService` (implements `auth.domain.JwtTokenProvider` & `common.security.JwtTokenVerifier`; RS256 via JDK 17 JCA), `OpaqueTokenGenerator`, `AuthProperties` (implements `AuthSettings`), `JpaSessionStatusChecker`, `DevUserSeeder` (opt-in via `tfx.auth.dev-seed.enabled=true`), `UserRepository` & `UserSessionRepository` (`@Param` JPQL enum bindings — zero hardcoded FQCNs), `UserSearchRepository`, `RoleRepository` (`findForUpdateByCode`), `DeskRepository`.
  - `auth/api/` — `AuthController` (8 `/api/v1/auth/*` endpoints), `UserManagementController` (11 `/api/v1/users/**` endpoints with `Cache-Control: no-store` on temporary credentials), `RefreshTokenCookieHelper`, `ClientMetadataSanitizer`, `ClientContextResolver`, Java `record` Request DTOs (`toString()` redacts passwords).
- **Immutable Audit Persistence & Query (`com.enterprise.tfx.audit.*` — flat module, zero `auth` imports in main or test):**
  - `AuditEventEntity` (`Persistable<UUID>` with `isNew() -> true` for direct append-only `INSERT`, Hibernate 6 `SqlTypes.JSON` -> PostgreSQL `JSONB`), `AuditEventJpaRepository` (exposes `save` & `findById` only — zero `delete*`), `AuditEventPublisher` / `DatabaseAuditEventPublisher` (`REQUIRED` for `publish` & `REQUIRES_NEW` for `publishIndependent`), `AuditEventQueryRepository`, `AuditQueryService`, `AuditQueryController` (`GET /api/v1/audit-events`, `@PreAuthorize("hasAuthority('AUDIT_READ')")`).
- **Limit Hook (`com.enterprise.tfx.limit.*` — flat module):**
  - `PreTradeLimitPort`, `LimitCheckCommand`, `LimitCheckResult`, `NoOpPreTradeLimitAdapter` (`tfx.features.limit-check.enabled=false`, returns explicit `SKIPPED_MVP`).

### C. Frontend (`frontend/` — React 18 / TypeScript 5 / Tailwind CSS v4 / Vite 6 / Vitest)
- **Tailwind CSS v4 Setup:** `tailwindcss@^4.3.5` + `@tailwindcss/vite@^4.3.5` registered in `frontend/vite.config.ts`, `@import "tailwindcss";` in `frontend/src/index.css` imported by `frontend/src/main.tsx`.
- **Reusable UI Primitives (`frontend/src/components/ui/`):** `Button.tsx`, `Input.tsx`, `Modal.tsx`, `StatusBadge.tsx`, `ErrorBanner.tsx` (Tailwind styled, WCAG AA focus rings & `role="alert"`, displays RFC 7807 `errorCode` + `traceId`).
- **Shared Utilities (`frontend/src/lib/`):** `problemDetailMapper.ts` (`parseProblemDetail`, `mapFieldErrors`, `toProblemDetail`, `createNetworkProblem`, `createClientValidationProblem`), `formatMoney.ts`, `formatUtcDate.ts`.
- **HTTP Client (`frontend/src/api/client.ts`):** In-memory RAM Access JWT holder (zero `localStorage`/`sessionStorage`), `credentials: 'include'`, W3C `traceparent`, `Idempotency-Key`, RFC 7807 `ApiProblemError`, and single-flight `401` silent token refresh retry.
- **Auth Feature (`frontend/src/features/auth/`):**
  - `types.ts`, `api/authApi.ts`, `api/useSessions.ts`.
  - `context/AuthProvider.tsx` (bootstraps session via single-flight `POST /api/v1/auth/refresh`, exposes `hasAuthority` and `clearSession`, manages `login`/`logout`/`logoutAll`/`changePassword`/`refreshProfile`).
  - `components/LoginForm.tsx`, `components/ChangePasswordForm.tsx`, `components/SessionPanel.tsx`.
- **User Management Feature (`frontend/src/features/users/`):**
  - `types.ts` (includes runtime-safe `parseUserStatusFilter`, `parseUserSortOption`, `userStatusBadgeTone`), `api/usersApi.ts`, `api/useUserDirectory.ts`, `api/useUserDetail.ts`.
  - `components/UserManagementPanel.tsx`, `components/CreateUserModal.tsx`, `components/RoleDeskSelector.tsx`, `components/OneTimePasswordBanner.tsx`.
  - Decomposed `components/UserDetailModal.tsx` (thin container) -> `UserProfileTab.tsx`, `UserRolesTab.tsx`, `UserSecurityTab.tsx`, `UserSessionsTab.tsx` + `<AuditEventsTable>` from `features/audit/`.
- **Standalone Audit Feature (`frontend/src/features/audit/`):**
  - `types.ts`, `api/auditApi.ts`, `api/useAuditEvents.ts`, `components/AuditEventsTable.tsx`, `__tests__/AuditEventsTable.test.tsx`.
- **Routing & App Shell (`frontend/src/routes/`):** `RouterContext.tsx`, `ProtectedRoute.tsx`, `AppLayout.tsx` (header, nav, user info, sign-out), `AppRoutes.tsx`, `App.tsx`.

### D. Unified Maven Build, Active Test Runner & VS Code Debug
- **Maven Multi-Module Workspace:** Root `pom.xml` (`tfx-workspace`) aggregating `backend/pom.xml` and `frontend/pom.xml` (`maven-antrun-plugin:3.1.0`, offline-capable `-o`), plus `mvnw.cmd`, `mvnw`, `.mvn/jvm.config` (`-Xmx2g`), `.mvn/wrapper/maven-wrapper.properties`.
- **Sequential Active Test Runner:** `run-test.cmd`, `stop-test.cmd` (cleanly stops local Backend `8080` & Frontend `5173` listeners), `scripts/run-active-test.ps1` (`-TestsOnly`, `-SkipTests`), `docs/operations/local-manual-test-guide.md`.
- **VS Code Debugging:** `.vscode/launch.json` (Java launch, Maven JDWP attach on `5005`, Chrome/Edge debug on `5173`, Fullstack compound), `.vscode/tasks.json`, `.vscode/extensions.json`.

---

## 2. Build, Run & Test Commands (Windows PowerShell)

> Respect `.agents/local-env.md`: JVM capped at `-Xmx2g` (`.mvn/jvm.config`); do NOT run Backend & Frontend full test suites concurrently; ask before starting Docker/Testcontainers.

```powershell
# Sequential full test suite (Backend -> Frontend, offline)
.\mvnw.cmd -B -o test

# Sequential full build & package (Backend JAR + Frontend Vite/Tailwind dist, offline)
.\mvnw.cmd -B -o package

# Narrow module verification (offline)
.\mvnw.cmd -B -o -pl backend test "-Dtest=AuthControllerTest"
.\mvnw.cmd -B -o -pl backend test
.\mvnw.cmd -B -o -pl frontend test

# Regenerate OpenAPI TypeScript types after approved changes to docs/architecture/openapi/tfx-v1.yaml
.\mvnw.cmd -pl frontend validate -Popenapi

# Local dev servers via Maven (2 terminals)
.\mvnw.cmd -pl backend spring-boot:run
.\mvnw.cmd -pl frontend validate -Pdev

# One-command sequential runner (from repo root; PowerShell requires .\ prefix)
.\run-test.cmd -TestsOnly
.\run-test.cmd -SkipTests
.\run-test.cmd
```

---

## 3. Environment Variables, Configuration Notes & Synthetic DEV Accounts

### Required & Optional Environment Variables (`.env` — Gitignored, ZERO Secrets in Git)
See template [.env.example](../.env.example). Local `.env` is configured and verified gitignored:
- `TFX_DB_URL`: Neon `-pooler` JDBC URL (`sslmode=require&channelBinding=require`) used by HikariCP at runtime.
- `TFX_FLYWAY_URL` (**`OD-10` Resolved**): Direct Neon JDBC URL (remove `-pooler` from hostname) bound to `spring.flyway.url` so Flyway advisory locks are never blocked by PgBouncer.
- `TFX_DB_USERNAME` / `TFX_DB_PASSWORD`: Neon DB credentials (never commit or log).
- `TFX_FLYWAY_BASELINE_ON_MIGRATE` / `TFX_FLYWAY_BASELINE_VERSION`: Defaults to `false` / `1` in `application.yml`. Set to `true` / `1` in local `.env` because Neon `public` already contained `playing_with_neon` + `V1` tables before `flyway_schema_history` existed; Neon now has `flyway_schema_history` at version `1` (`BASELINE`, `success=true`), so `V2` (User Management), `V3` (Idempotency/Outbox), `V4` (Reference Data), and `V5` (FX Deals) will migrate automatically.
- `TFX_DEV_SEED_ENABLED`: Defaults to `false` in `application.yml`; set `true` locally to run idempotent `DevUserSeeder`.
- `TFX_DEV_SEED_PASSWORD`: Random local DEV password meeting `BR-AUTH-01` (>= 12 chars, upper/lower/digit/special), stored **only** in local gitignored `.env`.
- `TFX_CORS_ALLOWED_ORIGINS`: Defaults to `http://localhost:5173`.
- `TFX_AUTH_COOKIE_SECURE`: Defaults to `true` (`HttpOnly; Secure; SameSite=Strict`). Works on `http://localhost:5173` in Chrome/Edge/Firefox; always test via `http://localhost:5173` (not `127.0.0.1` or LAN IP unless explicitly overriding `TFX_AUTH_COOKIE_SECURE=false` locally).
- `TFX_JWT_PRIVATE_KEY_PEM` / `TFX_JWT_PUBLIC_KEY_PEM`: Optional in local single-instance dev (`JwtTokenService` falls back to an ephemeral RSA-2048 keypair with `// shortcut:` warning); **mandatory via KMS/Vault before multi-instance, staging, or production**.

### Seeded Synthetic DEV Accounts (Verified in Neon PostgreSQL — BCrypt Cost 12)
Password is read from `TFX_DEV_SEED_PASSWORD` in local `.env`:
- **Desk `FX_HCM`:** `trader_hcm01` (`FO_TRADER`), `trader_hcm02` (`FO_TRADER`), `supervisor_hcm01` (`FO_SUPERVISOR`)
- **Desk `FX_HN`:** `trader_hn01` (`FO_TRADER`), `supervisor_hn01` (`FO_SUPERVISOR`)
- **Global / Admin (no single desk binding):** `risk_mo01` (`MO_RISK`), `bo_ops01` (`BO_OPERATOR`), `auditor01` (`AUDITOR`), `admin01` (`SYSTEM_ADMIN`)

---

## 4. Verification Status, Skipped Checks & Known Risks

### Verified Passing (Latest Run — `2026-12-16`)
- **Backend Unit, `@WebMvcTest` & Architecture Boundary Suite (`.\mvnw.cmd -B -o -pl backend clean test`):** **64/64 PASS** (19 test classes, including new `ArchitectureBoundaryTest` [8 tests] and `RepositoryJpqlContractTest` [2 tests], plus `AuditQueryControllerTest` decoupled via `StubJwtTokenVerifier`).
- **Frontend Suite & Production Build (`.\mvnw.cmd -B -o -pl frontend package`):** **PASS** — `tsc --noEmit` (0 errors), `eslint src` (0 errors), Vitest **9/9 files, 21/21 tests** (including new `AuditEventsTable.test.tsx` and expanded `problemDetailMapper.test.ts`), and `vite build` (`dist/` built cleanly, 61 modules).
- **Unified Sequential Monorepo Build (`.\mvnw.cmd -B -o package`):** **BUILD SUCCESS** (`tfx-backend` JAR + `tfx-frontend` Vite bundle).
- **Live Neon PostgreSQL 18.7 Verification:**
  - Flyway `flyway_schema_history` migrated cleanly from `v=1` to **`v=2` (`2 - add user management columns`, `0.540s`)** via direct endpoint (`TFX_FLYWAY_URL`); Hibernate 6.6 `ddl-auto: validate` passed on all tables including new `users` columns.
  - `DevUserSeeder` seeded 9/9 synthetic accounts (`$2a$12$`) and verified idempotent (`createdCount=0` on restart).
  - Live HTTP E2E verified: `/actuator/health/readiness` (`200`), unauth `/me` (`401`), `/login` (`200` + `HttpOnly; Secure; SameSite=Strict` cookie), `/me` (`200`), `/sessions` (`200`), `/refresh` rotation (`200`), replayed `R1` reuse detection (`401 AUTH_TOKEN_REUSE_DETECTED` + immediate family revocation blocking `R2` JWT with `401`), `/logout` (`204` + immediate `401`).
  - `trg_audit_events_immutable` verified directly on Neon: both `UPDATE` and `DELETE` on `audit_events` rejected with `ERROR: audit_events is append-only; UPDATE and DELETE are prohibited`.
- **Security Hygiene:** Zero `localStorage`/`sessionStorage`/`dangerouslySetInnerHTML` in runtime frontend code; zero passwords/JWTs/refresh tokens logged in backend.

### Skipped Items, Tracked Shortcuts & Risks
1. **Skipped Automated Checks:** No `@DataJpaTest`/Testcontainers persistence test suite executed (per `.agents/local-env.md`); interactive `Read-Host` mode of `run-active-test.ps1` and live manual Chrome visual QA of `TC-01..TC-10` remain for developer execution.
2. **PostgreSQL 18.7 vs Flyway 10.20 Warning:** Neon runs PostgreSQL `18.7` while Spring Boot 3.4.5 ships Flyway 10.20 (supports up to PG 17). Baseline/validate succeeded cleanly; watch Flyway behavior closely when running `V2`/`V3`/`V4`/`V5` migrations on Neon.
3. **Security Actions Before Staging/Prod:**
   - Rotate `TFX_DB_PASSWORD` in Neon Console (initial password was shared in Phase 0 chat).
   - Provide KMS/Vault-managed `TFX_JWT_PRIVATE_KEY_PEM` / `TFX_JWT_PUBLIC_KEY_PEM` (replaces ephemeral RSA-2048 `// shortcut:` in `JwtTokenService`).
   - Keep `NoOpPreTradeLimitAdapter` returning `SKIPPED_MVP` through MVP; replace with `DatabasePreTradeLimitAdapter` (`V6__init_limits.sql`, `SELECT ... FOR UPDATE`, Fail-Closed) in **Wave 2B**.
4. **Git Workspace State:** On branch `feat/new-feature` (HEAD `78a838a`), Architecture Remediation & Refactoring changes (Phases 0–7, including `docs/refactoring/` deliverables) remain uncommitted locally awaiting explicit human review & approval per `AGENTS.md` Gate 5.

---

## 5. Carry-Over Blueprint for Phase 2 & Phase 3

### Critical Technical Conventions to Preserve (Learned in Phase 1)
- **Hibernate 6 Assigned-UUID Entities:** For any entity with Java-assigned `UUID` `@Id`:
  - If it has `@Version Long version`, leave `version = null` in constructor (never `0L`), so Hibernate performs `persist()` instead of `merge()`.
  - If it has no `@Version`, implement `Persistable<UUID>` (`isNew() -> true` for append-only tables like `trade_events`/`outbox_events`, or `@Transient boolean newEntity` + `@PostLoad/@PostPersist` for mutable tables).
- **Spring Boot Bean Wiring:** Do NOT place `@ConditionalOnBean(<JpaRepository>)` on `@Component` classes (component scan runs before Spring Data JPA repository registration).
- **Transactions with Security/Domain Failures:** For audit/state writes that must persist even when throwing exceptions (e.g., `Idempotency` failure or `DENIED` audit), rely on `DatabaseAuditEventPublisher` (`REQUIRES_NEW`) or explicit `noRollbackFor`.
- **Contract-First Discipline:** Do NOT modify `docs/architecture/openapi/tfx-v1.yaml` unless approved (Gate 5); all Phase 2 & Phase 3 endpoints are already defined there.

### Phase 2 Scope (`T2.1` – `T2.3` — Next Session)
1. **Flyway `V3__init_idempotency_and_outbox.sql` + Common Infrastructure:**
   - Tables `idempotency_records` (`UNIQUE (idempotency_key, endpoint, actor_id)`) and `outbox_events` (partial index `idx_outbox_pending`) matching `ADR-0005` and `docs/standards/api-and-db-standards.md`.
   - `IdempotencyService` (SHA-256 canonical JSON hash, deterministic replay + `Idempotency-Replayed: true`, `409 IDEMPOTENCY_CONFLICT`, `409 IDEMPOTENCY_IN_PROGRESS`) and `OutboxEventWriter`.
2. **Flyway `V4__init_reference_data.sql` + `referencedata/` Module:**
   - Tables `currencies`, `currency_pairs`, `books` (`stp_enabled BOOLEAN NOT NULL DEFAULT FALSE`, `stp_max_amount_vnd`, `@Version`), `counterparties`, `holiday_calendars` + 100% synthetic seed (VND/USD/EUR/JPY, 4 pairs, 3 books across `FX_HCM` & `FX_HN` including 1 STP test book, 4 counterparties, sample holidays).
   - Endpoints matching `tfx-v1.yaml`: `GET /api/v1/reference-data/currency-pairs`, `GET /api/v1/reference-data/counterparties` (paginated, max 100), `GET /api/v1/reference-data/books` (filtered by `CurrentUserProvider.deskIds()` for FO roles), `PATCH /api/v1/reference-data/books/{bookId}/stp-config` (`@PreAuthorize("hasAuthority('BOOK_STP_ADMIN')")`, optimistic lock `expectedVersion`, writes before/after `audit_events`).
   - `BusinessDayCalculator` (weekends + dual-currency `holiday_calendars` for `T+2` spot value dates).
   - Keep `PreTradeLimitPort` + `NoOpPreTradeLimitAdapter` (`SKIPPED_MVP`) untouched and verified.

### Phase 3 Scope (`T3.1` – `T3.5` — Following Phase 2)
1. **Flyway `V5__init_fx_deals.sql` + `fxdeal/` Module:**
   - Tables `fx_deals` (with `chk_fx_deals_approval_sod` & `chk_fx_deals_rejector_sod`), `fx_deal_legs`, `contractual_cashflows`, `trade_events` (append-only).
   - `FxCalculator` (`BigDecimal` + `RoundingMode.HALF_UP` only, string wire money/rates, independent calculation tests), `FxDealStateMachine`, `StpPolicyEvaluator`.
   - `FxDealCommandService` & `FxDealQueryService` enforcing `Idempotency-Key`, `@Version`, `DeskScopeGuard` (same-Desk Anti-IDOR + Maker-Checker), `PreTradeLimitPort` (`SKIPPED_MVP`), atomic 2 `contractual_cashflows` + `outbox_events` (`FxDealBooked`/`FxDealCancelled`) + `audit_events`.
2. **Audit Query API (`audit/`):** `GET /api/v1/audit-events` (`@PreAuthorize("hasAuthority('AUDIT_READ')")`, paginated filters) is **already implemented** (`AuditQueryController` / `AuditQueryService`); reuse directly in Phase 3.
3. **Frontend FX & Audit UI:** `frontend/src/features/fx-deals/`, `frontend/src/features/reference-data/`, `frontend/src/features/audit/` using Tailwind CSS v4 primitives, string monetary inputs, `Idempotency-Key`, and `tfx-v1.d.ts`.
