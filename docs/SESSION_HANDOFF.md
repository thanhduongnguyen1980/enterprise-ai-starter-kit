# Active Session Handoff (`docs/SESSION_HANDOFF.md`)

> **Single Session State SSOT** — Keep ≤ 100 lines. Archive obsolete snapshots instead of creating parallel handoff files.

- **Project:** Treasury FX Engine (`TFX`) — Base Package `com.enterprise.tfx` (`project-profile.yaml`)
- **Last Updated:** `2026-12-19`
- **Active Branch:** `feat/audit-remediation` (uncommitted edits on top of `09e21a8`; prior remediation up to `09e21a8` already merged into `main` at `7e4a0eb`).
- **Current Stage (`[CURRENT]`):** Phases 1–4 + **Wave 2B Complete (Engine + Management API/UI, `V1..V13`)**:
  - **Wave 2B Pre-Trade Limit Engine & Hardening (`V10`, `V12`, `V13`):**
    - `V10__init_limits.sql` (applied baseline), `V11__add_query_indexes.sql`, `V12__harden_limits_schema.sql` (drop cross-module FKs, append-only triggers on `limit_breach_events`, `tfx_app` grants), `V13__init_limit_management_rbac.sql` (`LIMIT_READ`, `LIMIT_UPDATE` — `LIMIT_UPDATE` granted to `MO_RISK` only; 28 active permissions in `PermissionCatalog`).
    - 4-layer `limit/` module (`api/`, `application/`, `domain/`, `infrastructure/` + `PreTradeLimitPort`) enforced by `ArchitectureBoundaryTest` (10/10): `GET/POST /api/v1/limits`, `GET/PATCH /api/v1/limits/{limitId}`, `GET /api/v1/limits/utilizations`, `GET /api/v1/limits/breach-events`.
    - Zero N+1 via `ReferenceDataQueryService.getCounterpartySpecsByIds(...)` + `LimitUtilizationRepository.findByCounterpartyIdInAndStatusIn(...)`.
    - Frontend `frontend/src/features/limits/` (`LimitsPanel`, `LimitConfigModal`, `limitsApi`, `types`) wired into `/limits` route & navigation rail (`useNavigationPermissions`, `AppLayout`, `AppRoutes`) using Fluent 2 + Tailwind v4 coexistence & string-only `BigDecimal` formatting/validation.
  - **Tech Debt & Quality Hardening Completed:**
    - `AuthService.login()` refactored to run BCrypt verification & `auditLogger.publishIndependent(...)` **outside** the `PESSIMISTIC_WRITE` transaction (uses short `TransactionTemplate` block + `passwordHash` concurrency check) to prevent HikariCP pool exhaustion under concurrent login failures.
    - Fixed ESLint warning in `useReferenceData.ts` (`inFlightCoreLoadRef` replacing stale `loading` check); removed duplicate `hasAuthority` lookups in `AppRoutes.tsx`.
    - Added `LimitSchemaPostgresIntegrationTest` (`@Testcontainers(disabledWithoutDocker = true)` verifying `V1..V13`, zero cross-module FKs, append-only triggers, `LIMIT_READ`/`LIMIT_UPDATE`); kept `junit:junit` in `backend/pom.xml` (still excluding `org.hamcrest:hamcrest-core`) so Testcontainers `TestRule` compiles cleanly offline.
    - Added `CounterpartyLimitCommandServiceTest`, `CounterpartyLimitControllerTest`, `LimitsPanel.test.tsx`, `formatUtcDate.test.ts`, and `authEpoch` test in `client.test.ts`.
  - **Docs Sync Completed:** Deleted obsolete `docs/project-context/mvp-execution-plan.md` & `docs/project-context/`; synced `architecture/INDEX.md`, `module-dependency-matrix.md`, `operations/INDEX.md`, `local-manual-test-guide.md` (`TC-23`), `rbac-security-governance.md`, `rbac-permission-catalog.md`, `openapi/tfx-v1.yaml` → `frontend/src/api/generated/tfx-v1.d.ts`.

- **Verification Status (Exact Commands Executed `2026-12-19`):**
  - `.\mvnw.cmd -B -o -pl backend test` → `BUILD SUCCESS` (`Tests run: 138, Failures: 0, Errors: 0, Skipped: 1`; skipped = `LimitSchemaPostgresIntegrationTest` because Docker was not running).
  - `npm --prefix frontend run generate:openapi` → Exit `0` (regenerated `tfx-v1.d.ts` cleanly).
  - `npm --prefix frontend run typecheck` → Exit `0` (0 errors).
  - `npm --prefix frontend run lint` → Exit `0` (0 errors, **0 warnings**).
  - `npm --prefix frontend run test` → `44/45` passed initially; regex fix applied in `LimitsPanel.test.tsx` → `npm --prefix frontend run test -- src/features/limits/__tests__/LimitsPanel.test.tsx` passed `2/2` (`45/45` total, not re-run together after regex edit).
  - `npm --prefix frontend run build` → Exit `0` (`dist/assets/index-BN_6WN4J.js` built in 6.63s; Vite >500kB chunk size warning only).

- **Not Executed / Open Risks (Honest Carry-Over):**
  - **Live Neon DB (`V11`, `V12`, `V13`) & `OD-14` (`tfx_app`):** Not executed in sandbox (no network). Run `.\run-test.cmd` locally to apply `V11..V13` and execute `TC-16..TC-23`.
  - **Docker Testcontainers IT:** `LimitSchemaPostgresIntegrationTest` compiled cleanly and auto-skipped (Docker unavailable). Run with Docker Desktop enabled before Staging.
  - **CI Hardening (Requires Network):** `spotbugs-maven-plugin:4.8.6.0` is not cached offline; `<failOnError>false</failOnError>` (`backend/pom.xml:148`), `continue-on-error: true` on SpotBugs/`npm audit`, and unpinned `dependency-check/Dependency-Check_Action@main` remain open until online triage.
  - **Pre-Staging / Post-MVP:** KMS RSA keys (`RSK-02`), RBAC Model 2 Maker-Checker (`ADR-0007`), `OD-08` (NFR targets), `OD-09` (SSO/OIDC).
  - **Git Sync Note:** `feat/audit-remediation` is currently behind `main` (`cec7178` adds `frontend/target/` to `.gitignore`). Review, commit, and merge/push only with user approval.

- **Next Recommended Stage (`[TARGET]`):**
  1. Run `.\run-test.cmd` locally to verify `V11..V13` + `TC-16..TC-23` against Neon DB.
  2. Review & commit current changes on `feat/audit-remediation` (and pull/merge `main` to pick up `cec7178`).
  3. **Wave 3:** Contract-First design & implementation for Outbox Relay worker, `idempotency_records` purge job, and Settlement / SSI / ISO 20022.
