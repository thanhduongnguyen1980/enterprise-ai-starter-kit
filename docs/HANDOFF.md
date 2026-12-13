# Project Handover Summary — Phase 0 Complete (`docs/HANDOFF.md`)

- **Project:** Treasury FX Engine (`TFX`) — Base Package `com.enterprise.tfx`
- **Last Updated:** `2026-12-14`
- **Current Stage:** **`Phase 0 Completed`** -> Ready to start **`Phase 1 (Auth Option A, Session Rotation, Flyway V1 & Append-Only Audit DB)`**
- **Confirmed MVP Scope:** FX Spot only (extensible legs schema), 4-eyes Maker-Checker mandatory by default + optional Book-level STP when configured, Built-in Auth Option A (RS256 RAM JWT + Rotating `HttpOnly` Refresh Cookie), architecture-ready `PreTradeLimitPort` (`SKIPPED_MVP`, engine deferred to Wave 2B), `ISO/IEC 27001` + NHNN controls (`PCI-DSS` removed), Anti-IDOR scoped to same `DESK`.

---

## 1. Completed Work & Key Files Created/Modified

### A. Analysis, Preview & SSOT Docs
- `docs-preview/` (`README.md`, `01-prd-analysis.md`, `02-system-architecture.md`, `03-data-and-api-contracts.md`, `04-mvp-roadmap-and-tasks.md`) — Full BA & SA analysis aligned with confirmed decisions.
- `project-profile.yaml` — Updated `lifecycle_stage: "active-dev"`, `maker_checker_required: true`, removed `PCI-DSS`, set `architecture.style: "Modular Monolith"`.
- `docs/architecture/adr/ADR-0001..0006` — 6 Approved ADRs (Modular Monolith, Auth Option A, FX Lifecycle/4-Eyes/STP, Pre-Trade Limit Hook, PostgreSQL Idempotency/Outbox, Contract-First OpenAPI/RFC 7807).
- `docs/architecture/open-decisions.md`, `docs/architecture/INDEX.md`, `docs/domain/fx-spot-brd.md`, `docs/security/threat-model-mvp.md`, `docs/operations/INDEX.md` — Synchronized SSOT.

### B. Contract-First OpenAPI 3.1
- `docs/architecture/openapi/tfx-v1.yaml` — Full MVP API contract (`/api/v1/auth/*`, `/api/v1/reference-data/*` + Book STP config, `/api/v1/fx-deals/*` + `Idempotency-Key`, `/api/v1/audit-events`, Pagination Envelope, RFC 7807 `ProblemDetail`, string money/rates).
- `frontend/src/api/generated/tfx-v1.d.ts` — Auto-generated strict TypeScript types (1,263 lines; **never hand-edit**).

### C. Backend Foundation (`backend/` — Java 17 / Spring Boot 3.4.5 / Maven)
- `backend/pom.xml` — Dependencies: `web`, `validation`, `security`, `data-jpa`, `actuator`, `postgresql`, `flyway-core`, `flyway-database-postgresql`, `micrometer-registry-prometheus`, `micrometer-tracing-bridge-otel`, `test`, `spring-security-test`. Configured `maven-dependency-plugin:properties` + Surefire `-Xmx1g -javaagent:${net.bytebuddy:byte-buddy-agent:jar}`.
- `backend/src/main/resources/application.yml` — Neon JDBC defaults (no hardcoded password), `spring.config.import` for `.env`, `open-in-view: false`, UTC JPA timezone, native ECS JSON console logging, `spring.mvc.problemdetails.enabled: false`, actuator probes, `tfx.features.limit-check.enabled: false`.
- `backend/src/main/java/com/enterprise/tfx/`:
  - `TfxApplication.java`
  - `common/api/` — `GlobalExceptionHandler` (`@Order(HIGHEST_PRECEDENCE)`), `ProblemDetailFactory`, `ApiErrorCode`, `FieldValidationError`, `PageResponse`, typed domain exceptions.
  - `common/security/` — `SecurityConfig` (deny-by-default + RFC 7807 401/403), `AuthenticatedUser`, `CurrentUserProvider`, `SecurityContextCurrentUserProvider`, `DeskScopeGuard` (same-Desk Anti-IDOR + Maker-Checker).
  - `common/observability/` — `TraceCorrelationFilter` (W3C `traceparent`), `MaskingUtils`, `AuditEventRecord`, `AuditEventPublisher`, `LoggingAuditEventPublisher` (`// shortcut:` Phase 0 fallback).
  - `common/config/` — `ClockConfig` (UTC), `JacksonConfig`, `RestClientConfig` (explicit timeouts).
  - `limit/` — `PreTradeLimitPort`, `LimitCheckCommand`, `LimitCheckResult`, `NoOpPreTradeLimitAdapter` (`// shortcut:` returns `SKIPPED_MVP` until Wave 2B).
- `backend/src/test/java/com/enterprise/tfx/` — 4 test classes (**11/11 passing**): `GlobalExceptionHandlerControllerTest` (5), `MaskingUtilsTest` (2), `DeskScopeGuardTest` (3), `NoOpPreTradeLimitAdapterTest` (1).

### D. Frontend Foundation (`frontend/` — React 18 / TypeScript 5 / Vite / Vitest)
- `frontend/package.json`, `tsconfig.json`, `vite.config.ts`, `eslint.config.js`, `index.html`.
- `frontend/src/api/client.ts` — In-memory Access JWT holder (zero `localStorage`), `credentials: 'include'`, W3C `traceparent`, `Idempotency-Key`, RFC 7807 `ApiProblemError`.
- `frontend/src/lib/` — `problemDetailMapper.ts`, `formatMoney.ts` (string-only precision formatter), `formatUtcDate.ts`.
- `frontend/src/components/ui/` — `ErrorBanner.tsx` (accessible alert showing `errorCode` + `traceId`), `Button.tsx`.
- `frontend/src/routes/AppRoutes.tsx`, `App.tsx`, `main.tsx`.
- 4 Vitest + RTL test files (**4/4 files, 6/6 tests passing**).

### E. Environment & CI
- `.env.example` (git-tracked template) & `.env` (gitignored local Neon DB config — **zero secrets in Git**).
- `.github/workflows/ci.yml` — Separate `backend` (Java 17) and `frontend` (Node 20 + OpenAPI codegen + typecheck + lint + test) jobs.

---

## 2. Build, Run & Test Commands (Windows PowerShell)

> Respect `.agents/local-env.md`: keep Maven under `-Xmx2g`, do NOT run full Backend & Frontend suites concurrently, and ask before starting Docker/Testcontainers.

### Backend (Java 17.0.11 + Cached Maven 3.9.9)
*(Note: `mvn` is not currently on global `PATH`; use cached Maven 3.9.9 binary below or install Maven/wrapper.)*
```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
$env:MAVEN_OPTS = "-Xmx2g"
$MVN = "$env:USERPROFILE\.m2\wrapper\dists\apache-maven-3.9.9\apache-maven-3.9.9\bin\mvn.cmd"

# Compile check (offline)
& $MVN -B -o -f backend/pom.xml test-compile

# Single test class (narrow verification)
& $MVN -B -o -f backend/pom.xml test "-Dtest=GlobalExceptionHandlerControllerTest"

# Full backend unit & slice test suite (offline)
& $MVN -B -o -f backend/pom.xml test

# Run Spring Boot locally (loads Neon DB config from gitignored .env; port 8080)
& $MVN -f backend/pom.xml spring-boot:run
```

### Frontend (Node 26.15 / npm 11.21 — React 18 + Vite + Vitest)
*(Note: Tailwind CSS is **NOT** installed in Phase 0; native minimal styles are used. See Section 4 if Tailwind is desired for Phase 1.)*
```powershell
# Regenerate TypeScript types after editing docs/architecture/openapi/tfx-v1.yaml
npm --prefix frontend run generate:openapi

# Typecheck, lint, and tests
npm --prefix frontend run typecheck
npm --prefix frontend run lint
npm --prefix frontend run test

# Single test file (narrow verification)
npm --prefix frontend run test -- src/api/__tests__/client.test.ts

# Production build / Local dev server (port 5173, proxies /api -> localhost:8080)
npm --prefix frontend run build
npm --prefix frontend run dev
```

---

## 3. Environment Variables & Synthetic Test Accounts

### Environment Variables (`.env` — Gitignored)
Copy `.env.example` to `.env` (already created locally with Neon credentials, ignored by `.gitignore`):
- `TFX_DB_URL`: `jdbc:postgresql://ep-cool-union-bi2lutbw-pooler.c-5.ap-southeast-1.aws.neon.tech/neondb?sslmode=require&channelBinding=require`
- `TFX_DB_USERNAME`: `neondb_owner`
- `TFX_DB_PASSWORD`: *(stored only in local `.env` / secret manager — never commit or log)*

### Test Accounts & Synthetic Fixtures
- **Phase 0 (`[CURRENT]`):** No database tables or seeded login accounts exist yet. Backend `@WebMvcTest` uses Spring Security `@WithMockUser` and synthetic in-memory UUIDs.
- **Planned Phase 1 DEV Seed (`V1__init_auth_and_audit.sql`, 100% synthetic):**
  - 2 Desks: `FX_HCM`, `FX_HN`
  - Accounts to seed with synthetic DEV passwords (hashed via Argon2id/BCrypt, never used in Prod): `trader_hcm01` (`FO_TRADER`, `FX_HCM`), `trader_hcm02` (`FO_TRADER`, `FX_HCM`), `supervisor_hcm01` (`FO_SUPERVISOR`, `FX_HCM`), `trader_hn01` (`FO_TRADER`, `FX_HN`), `supervisor_hn01` (`FO_SUPERVISOR`, `FX_HN`), `risk_mo01` (`MO_RISK`), `bo_ops01` (`BO_OPERATOR`), `auditor01` (`AUDITOR`), `admin01` (`SYSTEM_ADMIN`).

---

## 4. Open Items, Shortcuts & Notes for Phase 1

1. **Security Action Recommended:** Rotate the Neon DB password in the Neon Console (the initial password was shared in chat during Phase 0) and update local `.env`.
2. **Neon Pooler + Flyway Note (`OD-10`):** Neon `-pooler` runs PgBouncer; if `V1__init_auth_and_audit.sql` encounters advisory lock issues during Flyway migration in Phase 1, configure `spring.flyway.url` to Neon's direct endpoint (remove `-pooler` from hostname).
3. **Dependencies Requiring Approval at Phase 1 Start (`OD-11`, `AGENTS.md` Gate 5):**
   - **Backend RS256 JWT:** Add `org.springframework.security:spring-security-oauth2-jose` (Nimbus JOSE+JWT) or `io.jsonwebtoken` for RS256 Access JWT issuance/verification (BCrypt/Argon2 password encoding is already provided by `spring-security-crypto`).
   - **Frontend Tailwind CSS:** Confirm whether to install `tailwindcss` (+ `@tailwindcss/vite`) before building Phase 1 Login/Session UI components.
4. **Tracked Phase 0 Shortcuts (`// shortcut:`):**
   - `LoggingAuditEventPublisher.java` — Replace in Phase 1 with PostgreSQL append-only `audit_events` repository (`INSERT`/`SELECT` DB grants only).
   - `NoOpPreTradeLimitAdapter.java` — Keep returning explicit `SKIPPED_MVP` through MVP; replace with `DatabasePreTradeLimitAdapter` (`V5__init_limits.sql`, `SELECT ... FOR UPDATE`, Fail-Closed) in **Wave 2B**.
5. **Uncommitted Workspace:** All Phase 0 changes remain uncommitted locally (respecting Human Approval Gate 5 — commit only when explicitly instructed). Empty pre-existing folder `docs-priview/` was left untouched.
