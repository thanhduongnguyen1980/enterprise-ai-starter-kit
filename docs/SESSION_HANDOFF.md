# Active Session Handoff (`docs/SESSION_HANDOFF.md`)

> **Single Session State SSOT** — Keep ≤ 100 lines. Archive obsolete snapshots instead of creating parallel handoff files.

- **Project:** Treasury FX Engine (`TFX`) — Base Package `com.enterprise.tfx` (`project-profile.yaml`)
- **Last Updated:** `2026-12-17`
- **Current Stage (`[CURRENT]`):** Phase 1 (Auth Option A + Admin User Management `V2` + Append-Only Audit + Architecture Remediation), **Dynamic RBAC (`ADR-0007` / `V3`, Option T1 clean cutover, Render/Vercel CI/CD)**, and **Frontend Microsoft Fluent 2 (`@fluentui/react-components`) + Tailwind v4 Coexistence UI** completed.
- **Next Stages (`[TARGET]`):** Phase 2 (`V4` Idempotency/Outbox per `ADR-0005`, `ADR-0008` `desks` ownership, `V5` Reference Data + Book STP Config + `BusinessDayCalculator`) -> Phase 3 (`V6` FX Spot Deals).

---

## 1. Approved Architecture & Contract SSOT
- **ADRs (`docs/architecture/adr/`):** `ADR-0001..0007` are **Approved** (do NOT alter without Human Approval Gate `AGENTS.md` §5).
- **Open Decisions (`docs/architecture/open-decisions.md`):** `OD-01..06`, `OD-10..13` **Closed** (`ADR-0008` `desks` ownership deferred); `OD-07` defaulted; `OD-08`/`OD-09` post-MVP; `OD-14` open & `OD-15` partial (SCA/SAST open) pre-staging.
- **Git Baseline (at handoff):** `users-management` (`1707cd0`) merged cleanly into `main` (`b75bb13`) and pushed to `origin` (`feat/auth-and-tailwind`, `feat/new-feature` at `02e7028`).
- **OpenAPI 3.1 Contract:** `docs/architecture/openapi/tfx-v1.yaml` -> generates `frontend/src/api/generated/tfx-v1.d.ts` (never hand-edit).
- **RBAC Governance (`ADR-0007`):** `docs/security/rbac-permission-catalog.md` + `docs/security/rbac-security-governance.md` (Option T1 clean cutover, `SYSTEM_ADMIN`/`AUDITOR` locked, Model 1 MVP -> Model 2 Maker-Checker before Staging/Prod).

## 2. Implemented Modules Snapshot (`[CURRENT]`)
- **Backend (`backend/`, Java 17 / Spring Boot 3.4.5 / PostgreSQL + Flyway `V1..V3`):**
  - `common/` — RFC 7807 `GlobalExceptionHandler`, `SecurityConfig` (deny-by-default), `JwtAuthenticationFilter`, `TraceCorrelationFilter`, `MaskingUtils`, UTC `ClockConfig`.
  - `auth/` — Strict acyclic 4-layer DAG (`api/`, `application/`, `domain/`, `infrastructure/`) verified by `ArchitectureBoundaryTest` and `RepositoryJpqlContractTest`; RS256 RAM JWT + rotating `HttpOnly` cookie + lockout + reuse detection + Admin User Management (`UC01..05`) + Dynamic DB-backed RBAC (`V3__init_dynamic_rbac.sql`, `RoleManagementController`/`Service`, `PermissionSodPolicy`, `PermissionCatalogIntegrityValidator`, Option T1 cutover).
  - `audit/` — Flat append-only module (`trg_audit_events_immutable` DB trigger + `GET /api/v1/audit-events`).
  - `limit/` — Flat `PreTradeLimitPort` + `NoOpPreTradeLimitAdapter` (`SKIPPED_MVP`; Wave 2B hook).
- **Frontend (`frontend/`, React 18 / TS 5 / Fluent 2 `@fluentui/react-components` + Tailwind CSS v4 / Vite 6 / Vitest):**
  - `App.tsx` (`<FluentProvider theme={webLightTheme}>`) + `index.css` (`@theme inline` semantic tokens & 3-layer surface hierarchy `canvas`/`surface`/`surface-subtle`), `api/client.ts` (RAM JWT, `timeoutMs`, single-flight 401 refresh, W3C `traceparent`, RFC 7807 + HTTP 504 mapping), `components/ui/` (Fluent `<MessageBar>`/`<Dialog>`/`<Button>`/`<Input>`/`<StatusBadge>`, `ErrorBoundary`), `features/{auth,users,roles,audit}/` (`Table`, `TabList`, `Tag`, hairline selectors, `tfx_session_hint` non-sensitive bootstrap cookie, `90s` login / `8s` refresh timeouts), `lib/`, `routes/`, `ui-playground/` (DEV-only Fluent 2 living reference at `/ui-playground`).
- **Build, CI/CD & Local Ops:** Unified sequential Maven workspace (`pom.xml`, `-Xmx2g` in `.mvn/jvm.config`), `.github/workflows/{ci,backend-ci-cd,frontend-ci-cd}.yml` (`ci.yml` runs `npm ci`, OpenAPI diff drift check on `tfx-v1.d.ts`, frontend `typecheck`/`lint`/`test`/`build`; Render/Vercel CD), `run-test.cmd` / `run-test-skiptest.cmd` / `stop-test.cmd`, `docs/operations/local-manual-test-guide.md`.

## 3. Environment & Synthetic DEV Notes (`.env` — Gitignored)
- Template: `.env.example`. Critical keys: `TFX_DB_URL` (Neon `-pooler`), `TFX_FLYWAY_URL` (direct Neon endpoint without `-pooler` per `OD-10`), `TFX_DEV_SEED_ENABLED`, `TFX_DEV_SEED_PASSWORD`, `TFX_AUTH_COOKIE_SECURE` (test via `http://localhost:5173`), `TFX_JWT_PRIVATE_KEY_PEM` / `TFX_JWT_PUBLIC_KEY_PEM` (KMS/Vault required before staging/prod).
- **Seeded Synthetic Accounts (BCrypt 12):** `trader_hcm01/02`, `supervisor_hcm01` (`FX_HCM`); `trader_hn01`, `supervisor_hn01` (`FX_HN`); `risk_mo01`, `bo_ops01`, `auditor01`, `admin01`.

## 4. Critical Technical Conventions & Known Risks
- **Hibernate 6 Assigned-UUID Entities:** Leave `@Version Long version = null` on new inserts (never `0L`), or implement `Persistable<UUID>` when there is no `@Version`.
- **Spring Wiring & Transactions:** Do NOT use `@ConditionalOnBean(<JpaRepository>)` on `@Component`; use `REQUIRES_NEW` (`DatabaseAuditEventPublisher`) or `noRollbackFor` when audit/lockout state must survive thrown exceptions.
- **PostgreSQL 18.7 vs Flyway 10.20:** Neon runs PG 18.7 while Flyway 10.20 officially targets up to PG 17 — watch migration output closely on `V3+`.
- **Pre-Staging Security Actions:** Rotate `TFX_DB_PASSWORD`; configure KMS/Vault RS256 keys (replaces ephemeral dev fallback); enable RBAC Model 2 Maker-Checker before Staging/Prod; replace `NoOpPreTradeLimitAdapter` in Wave 2B.
- **Local Constraints (`.agents/local-env.md`):** Never run Backend & Frontend full test suites concurrently; ask before starting Docker/Testcontainers.

## 5. Next Session Immediate Priorities
1. **Phase 2 (Next):** `V4` Idempotency & Outbox (`ADR-0005`), resolve `ADR-0008` (`desks` ownership between `auth/` and `referencedata/`), then `V5` Reference Data + Book STP Config + `BusinessDayCalculator`.
2. **Phase 3 (Following Phase 2):** `V6` FX Spot Deals (`fxdeal/`), `FxCalculator`, `FxDealStateMachine`, `StpPolicyEvaluator`, and Frontend FX/Reference Data views.
3. **Pre-Staging Hardening (`OD-14`, `OD-15`, `ADR-0007` Model 2):** Remove hardcoded Neon fallback & enforce `tfx_app` least-privilege DB role, add SCA/SAST scans to CI (OpenAPI drift + `npm run build` already wired in `ci.yml`), and enable RBAC Model 2 Maker-Checker before Staging/Prod.
